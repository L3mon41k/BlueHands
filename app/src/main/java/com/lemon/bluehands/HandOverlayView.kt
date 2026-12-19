package com.lemon.bluehands

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Soft translucent hand-shaped overlay. MediaPipe landmarks drive a filled palm
 * and broad rounded fingers; no bone/landmark sticks are drawn.
 */
class HandOverlayView(context: Context) : View(context) {
    @Volatile private var hands: List<List<FloatArray>> = emptyList()
    @Volatile private var sourceWidth = 1
    @Volatile private var sourceHeight = 1

    private val density = resources.displayMetrics.density
    private val palmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x6652DFFF
        style = Paint.Style.FILL
    }
    private val palmEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAA9AEFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
    }
    private val fingerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x7752DFFF
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fingerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x3352DFFF
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x669FF4FF
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fingertip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAA9FF5FF.toInt()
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
        // Match PreviewView.FILL_CENTER crop, instead of stretching landmarks to the screen.
        val scale = max(width / frameW, height / frameH)
        val dx = (width - frameW * scale) * 0.5f
        val dy = (height - frameH * scale) * 0.5f

        hands.forEach { points ->
            if (points.size < 21) return@forEach
            fun x(i: Int) = points[i][0] * frameW * scale + dx
            fun y(i: Int) = points[i][1] * frameH * scale + dy
            val handSpan = max(12f * density, distance(x(5), y(5), x(17), y(17)))
            val palmWidth = handSpan * 0.92f

            // A rounded palm silhouette following the heel and four knuckles.
            val palm = Path().apply {
                moveTo(x(0), y(0))
                cubicTo(x(1), y(1), x(2), y(2), x(5), y(5))
                cubicTo(x(7), y(7), x(8), y(8), x(9), y(9))
                cubicTo(x(11), y(11), x(12), y(12), x(13), y(13))
                cubicTo(x(15), y(15), x(16), y(16), x(17), y(17))
                cubicTo(x(18), y(18), x(19), y(19), x(20), y(20))
                lineTo(x(0), y(0))
                close()
            }
            canvas.drawPath(palm, palmPaint)
            canvas.drawPath(palm, palmEdge)

            // Draw each finger as a wide, rounded translucent surface, not a skeleton.
            val chains = listOf(
                intArrayOf(1, 2, 3, 4), intArrayOf(5, 6, 7, 8),
                intArrayOf(9, 10, 11, 12), intArrayOf(13, 14, 15, 16),
                intArrayOf(17, 18, 19, 20)
            )
            chains.forEachIndexed { index, chain ->
                val widthFactor = if (index == 0) 0.19f else 0.155f
                val base = max(5.5f * density, palmWidth * widthFactor)
                val path = Path().apply {
                    moveTo(x(chain[0]), y(chain[0]))
                    cubicTo(
                        x(chain[1]), y(chain[1]),
                        x(chain[2]), y(chain[2]),
                        x(chain[3]), y(chain[3])
                    )
                }
                fingerGlow.strokeWidth = base * 1.9f
                fingerFill.strokeWidth = base
                highlight.strokeWidth = max(1.2f * density, base * 0.12f)
                canvas.drawPath(path, fingerGlow)
                canvas.drawPath(path, fingerFill)
                canvas.drawPath(path, highlight)
                canvas.drawCircle(x(chain[3]), y(chain[3]), base * 0.47f, fingertip)
            }

            // Subtle palm sheen gives the translucent surface a PICO-like holographic look.
            val cx = (x(5) + x(17) + x(0)) / 3f
            val cy = (y(5) + y(17) + y(0)) / 3f
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, palmWidth * 0.8f,
                    intArrayOf(0x447FEAFF, 0x007FEAFF),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(palm, sheen)
        }
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}
