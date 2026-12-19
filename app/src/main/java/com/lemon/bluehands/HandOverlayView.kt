package com.lemon.bluehands

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.max
import kotlin.math.sqrt

/** Opaque skeletal hand overlay driven by MediaPipe hand landmarks. */
class HandOverlayView(context: Context) : View(context) {
    @Volatile private var hands: List<List<FloatArray>> = emptyList()
    @Volatile private var sourceWidth = 1
    @Volatile private var sourceHeight = 1

    private val bonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE8E0CC.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val jointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3EBDD.toInt()
        style = Paint.Style.FILL
    }

    fun setHands(value: List<List<FloatArray>>, frameWidth: Int, frameHeight: Int) {
        hands = value
        sourceWidth = max(1, frameWidth)
        sourceHeight = max(1, frameHeight)
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val frameW = sourceWidth.toFloat()
        val frameH = sourceHeight.toFloat()
        val scale = max(width / frameW, height / frameH)
        val dx = (width - frameW * scale) * 0.5f
        val dy = (height - frameH * scale) * 0.5f

        hands.forEach { points ->
            if (points.size < 21) return@forEach
            fun x(i: Int) = points[i][0] * frameW * scale + dx
            fun y(i: Int) = points[i][1] * frameH * scale + dy

            val span = max(12f * resources.displayMetrics.density,
                distance(x(5), y(5), x(17), y(17)))
            val thickness = max(2.5f * resources.displayMetrics.density, span * 0.075f)
            bonePaint.strokeWidth = thickness

            // Palm bones: wrist to the four metacarpal bases.
            val palmBones = arrayOf(
                intArrayOf(0, 5), intArrayOf(0, 9),
                intArrayOf(0, 13), intArrayOf(0, 17)
            )
            palmBones.forEach { drawBone(canvas, x(it[0]), y(it[0]), x(it[1]), y(it[1])) }

            // Thumb and four fingers, including every phalanx.
            val chains = arrayOf(
                intArrayOf(0, 1, 2, 3, 4),
                intArrayOf(0, 5, 6, 7, 8),
                intArrayOf(0, 9, 10, 11, 12),
                intArrayOf(0, 13, 14, 15, 16),
                intArrayOf(0, 17, 18, 19, 20)
            )
            chains.forEach { chain ->
                for (i in 0 until chain.size - 1) {
                    val a = chain[i]
                    val b = chain[i + 1]
                    drawBone(canvas, x(a), y(a), x(b), y(b))
                }
            }

            // Solid joints, with no palm fill, glow, or transparency.
            val jointRadius = thickness * 0.72f
            for (i in 0 until 21) {
                canvas.drawCircle(x(i), y(i), jointRadius, jointPaint)
            }
        }
    }

    private fun drawBone(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
        canvas.drawLine(x1, y1, x2, y2, bonePaint)
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        return sqrt(dx * dx + dy * dy)
    }
}
