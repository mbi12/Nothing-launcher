package com.nothing.launcher.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/** Solid rounded level indicator used by the battery widget. */
class DotBarView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var progress: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var barColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }
    var trackColor: Int = Color.rgb(64, 64, 64)
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = height * 0.22f
        val top = inset
        val bottom = height - inset
        val radius = (bottom - top) / 2f
        paint.color = trackColor
        canvas.drawRoundRect(RectF(0f, top, width.toFloat(), bottom), radius, radius, paint)
        val fillWidth = width * progress
        if (fillWidth > 0f) {
            paint.color = barColor
            canvas.drawRoundRect(RectF(0f, top, fillWidth, bottom), radius, radius, paint)
        }
    }
}
