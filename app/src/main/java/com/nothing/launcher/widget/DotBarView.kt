package com.nothing.launcher.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class DotBarView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var progress: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var dotColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = 12
        val spacing = width / count.toFloat()
        val radius = (spacing * 0.22f).coerceAtLeast(1f)
        paint.color = dotColor
        for (i in 0 until count) {
            paint.alpha = if (i / (count - 1f) <= progress) 255 else 55
            canvas.drawCircle(spacing * i + spacing / 2f, height / 2f, radius, paint)
        }
    }
}
