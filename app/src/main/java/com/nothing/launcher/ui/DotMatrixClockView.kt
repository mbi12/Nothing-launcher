package com.nothing.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Canvas dot-matrix clock. Updates only from system time broadcasts, never a timer loop. */
class DotMatrixClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var is24Hour: Boolean = true
        set(value) { field = value; updateTime() }
    var dotColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }
    var onMinuteTick: (() -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var timeText = ""
    private var periodText = ""
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateTime()
            onMinuteTick?.invoke()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        updateTime()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            try {
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                registered = true
            } catch (_: Throwable) { registered = false }
        }
        updateTime()
        onMinuteTick?.invoke()
    }

    override fun onDetachedFromWindow() {
        if (registered) {
            try { context.unregisterReceiver(receiver) } catch (_: IllegalArgumentException) {}
            registered = false
        }
        super.onDetachedFromWindow()
    }

    private fun updateTime() {
        val now = Date()
        // Keep digits and AM/PM glyphs deterministic for the Canvas dot font.
        timeText = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", Locale.US).format(now)
        periodText = if (is24Hour) "" else SimpleDateFormat("a", Locale.US).format(now)
        contentDescription = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.US).format(now)
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val units = measureUnits(timeText, false) + if (periodText.isEmpty()) 0 else 9
        val desiredHeight = (72 * resources.displayMetrics.density).toInt()
        val desiredWidth = (units * desiredHeight / 9f + 8 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paint.color = dotColor
        val mainUnits = measureUnits(timeText, false).coerceAtLeast(1)
        val totalUnits = mainUnits + if (periodText.isEmpty()) 0 else 9
        val spacing = minOf(
            (height - paddingTop - paddingBottom) / 9f,
            (width - paddingLeft - paddingRight) / totalUnits.toFloat()
        ).coerceAtLeast(1f)
        val radius = spacing * 0.22f
        val drawnWidth = totalUnits * spacing
        val startX = paddingLeft + (width - paddingLeft - paddingRight - drawnWidth) / 2f
        val startY = paddingTop + (height - paddingTop - paddingBottom - 7 * spacing) / 2f
        var x = startX
        timeText.forEach { char ->
            val glyph = FONT[char] ?: FONT[' ']
            if (glyph != null) {
                drawGlyph(canvas, glyph, x, startY, spacing, radius)
                x += (glyph[0].length + 1) * spacing
            }
        }
        if (periodText.isNotEmpty()) {
            x += spacing
            val smallSpacing = spacing * 0.72f
            periodText.uppercase(Locale.getDefault()).forEach { char ->
                val glyph = MINI_FONT[char]
                if (glyph != null) {
                    drawGlyph(canvas, glyph, x, startY, smallSpacing, radius * 0.72f)
                    x += (glyph[0].length + 1) * smallSpacing
                }
            }
        }
    }

    private fun drawGlyph(canvas: Canvas, glyph: List<String>, x: Float, y: Float, spacing: Float, radius: Float) {
        glyph.forEachIndexed { row, line ->
            line.forEachIndexed { column, value ->
                if (value == 'X') canvas.drawCircle(x + column * spacing, y + row * spacing, radius, paint)
            }
        }
    }

    private fun measureUnits(text: String, mini: Boolean): Int {
        val font = if (mini) MINI_FONT else FONT
        if (text.isEmpty()) return 0
        return text.sumOf { char -> ((font[char]?.get(0)?.length ?: 2) + 1) } - 1
    }

    companion object {
        private val FONT = mapOf(
            '0' to listOf(".XXX.", "X...X", "X..XX", "X.X.X", "XX..X", "X...X", ".XXX."),
            '1' to listOf("..X..", ".XX..", "..X..", "..X..", "..X..", "..X..", ".XXX."),
            '2' to listOf(".XXX.", "X...X", "....X", "...X.", "..X..", ".X...", "XXXXX"),
            '3' to listOf("XXXX.", "....X", "....X", ".XXX.", "....X", "....X", "XXXX."),
            '4' to listOf("...X.", "..XX.", ".X.X.", "X..X.", "XXXXX", "...X.", "...X."),
            '5' to listOf("XXXXX", "X....", "X....", "XXXX.", "....X", "X...X", ".XXX."),
            '6' to listOf(".XXX.", "X....", "X....", "XXXX.", "X...X", "X...X", ".XXX."),
            '7' to listOf("XXXXX", "....X", "...X.", "..X..", ".X...", ".X...", ".X..."),
            '8' to listOf(".XXX.", "X...X", "X...X", ".XXX.", "X...X", "X...X", ".XXX."),
            '9' to listOf(".XXX.", "X...X", "X...X", ".XXXX", "....X", "....X", ".XXX."),
            ':' to listOf(".", ".", "X", ".", ".", "X", "."),
            ' ' to listOf("..", "..", "..", "..", "..", "..", "..")
        )
        private val MINI_FONT = mapOf(
            'A' to listOf(".X.", "X.X", "XXX", "X.X", "X.X"),
            'P' to listOf("XX.", "X.X", "XX.", "X..", "X.."),
            'M' to listOf("X.X", "XXX", "XXX", "X.X", "X.X")
        )
    }
}
