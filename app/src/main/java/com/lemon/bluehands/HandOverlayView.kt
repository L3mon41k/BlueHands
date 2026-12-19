package com.lemon.bluehands

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.max

class HandOverlayView(context: Context) : View(context) {
    @Volatile private var hands: List<List<FloatArray>> = emptyList()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x6652DFFF
        style = Paint.Style.FILL
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC83E9FF.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2.5f * resources.displayMetrics.density
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x3352DFFF
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 10f * resources.displayMetrics.density
    }

    fun setHands(value: List<List<FloatArray>>) {
        hands = value
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val snapshot = hands
        snapshot.forEach { points ->
            if (points.size < 21) return@forEach
            val sx = width.toFloat()
            val sy = height.toFloat()
            fun x(i: Int) = points[i][0] * sx
            fun y(i: Int) = points[i][1] * sy

            // Filled palm silhouette: wrist, knuckles, and outer palm.
            val palm = Path().apply {
                moveTo(x(0), y(0))
                lineTo(x(1), y(1)); lineTo(x(2), y(2)); lineTo(x(3), y(3)); lineTo(x(4), y(4))
                lineTo(x(5), y(5)); lineTo(x(9), y(9)); lineTo(x(13), y(13))
                lineTo(x(17), y(17)); lineTo(x(0), y(0)); close()
            }
            canvas.drawPath(palm, fill)
            canvas.drawPath(palm, edge)

            // Broad, tapered-looking fingers rather than thin skeleton lines.
            val chains = listOf(
                intArrayOf(1, 2, 3, 4), intArrayOf(5, 6, 7, 8),
                intArrayOf(9, 10, 11, 12), intArrayOf(13, 14, 15, 16),
                intArrayOf(17, 18, 19, 20)
            )
            chains.forEachIndexed { index, chain ->
                val baseWidth = max(7f, (x(5) - x(17)).let { kotlin.math.abs(it) } * if (index == 0) 0.19f else 0.16f)
                val path = Path().apply {
                    moveTo(x(chain[0]), y(chain[0]))
                    lineTo(x(chain[1]), y(chain[1]))
                    lineTo(x(chain[2]), y(chain[2]))
                    lineTo(x(chain[3]), y(chain[3]))
                }
                canvas.drawPath(path, glow.apply { strokeWidth = baseWidth * 1.8f })
                canvas.drawPath(path, edge.apply { strokeWidth = baseWidth })
            }
        }
    }
}
