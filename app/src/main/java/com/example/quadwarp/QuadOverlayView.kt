
package com.example.quadwarp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class QuadOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    val points = mutableListOf<PointF>()

    var onPointsChanged: (() -> Unit)? = null

    private var dragging = -1
    private val radius = 30f

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.YELLOW
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GREEN
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        isFakeBoldText = true
    }

    fun clearPoints() {
        points.clear()
        dragging = -1
        invalidate()
        onPointsChanged?.invoke()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (points.size >= 2) {
            for (i in 0 until points.size - 1) {
                canvas.drawLine(
                    points[i].x,
                    points[i].y,
                    points[i + 1].x,
                    points[i + 1].y,
                    linePaint
                )
            }

            if (points.size == 4) {
                canvas.drawLine(
                    points[3].x,
                    points[3].y,
                    points[0].x,
                    points[0].y,
                    linePaint
                )
            }
        }

        points.forEachIndexed { index, point ->
            canvas.drawCircle(point.x, point.y, 13f, dotPaint)
            canvas.drawText(
                (index + 1).toString(),
                point.x + 17f,
                point.y - 14f,
                textPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(0f, width.toFloat())
        val y = event.y.coerceIn(0f, height.toFloat())

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = points.indexOfFirst {
                    hypot(it.x - x, it.y - y) <= radius
                }

                if (dragging == -1 && points.size < 4) {
                    points.add(PointF(x, y))
                    dragging = points.lastIndex
                    invalidate()
                    onPointsChanged?.invoke()
                }

                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragging >= 0) {
                    points[dragging].set(x, y)
                    invalidate()
                    onPointsChanged?.invoke()
                }
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                dragging = -1
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }

        return true
    }
}
