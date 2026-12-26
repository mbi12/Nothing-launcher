package com.nothing.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Analog Nothing OS-style clock, with readable digital and optional dot-matrix alternatives. */
class DotMatrixClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var is24Hour: Boolean = true
        set(value) { field = value; updateTime() }
    var dotColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }
    var accentColor: Int = Color.rgb(120, 120, 120)
        set(value) { field = value; invalidate() }
    var clockBackgroundColor: Int = Color.TRANSPARENT
        set(value) { field = value; invalidate() }
    var clockStyle: String = "analog"
        set(value) {
            field = if (value in setOf("analog", "solid", "dots")) value else "analog"
            requestLayout()
            invalidate()
        }
    var onMinuteTick: (() -> Unit)? = null

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var timeText = ""
    private var periodText = ""
    private var hourValue = 0
    private var minuteValue = 0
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
            try { context.unregisterReceiver(receiver) } catch (_: Throwable) {}
            registered = false
        }
        super.onDetachedFromWindow()
    }

    private fun updateTime() {
        val now = Date()
        val calendar = Calendar.getInstance().apply { time = now }
        hourValue = calendar.get(Calendar.HOUR_OF_DAY)
        minuteValue = calendar.get(Calendar.MINUTE)
        timeText = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", Locale.US).format(now)
        periodText = if (is24Hour) "" else SimpleDateFormat("a", Locale.US).format(now)
        contentDescription = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.US).format(now)
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        if (clockStyle == "analog") {
            val desired = (144 * density).toInt()
            setMeasuredDimension(resolveSize(desired, widthMeasureSpec), resolveSize(desired, heightMeasureSpec))
            return
        }
        if (clockStyle == "dots") {
            val units = measureUnits(timeText, false) + if (periodText.isEmpty()) 0 else 9
            val desiredHeight = (72 * density).toInt()
            val desiredWidth = (units * desiredHeight / 9f + 8 * density).toInt()
            setMeasuredDimension(resolveSize(desiredWidth, widthMeasureSpec), resolveSize(desiredHeight, heightMeasureSpec))
            return
        }
        textPaint.textSize = 68f * density
        periodPaint.textSize = 18f * density
        val accentWidth = 6f * density
        val gap = 10f * density
        val periodWidth = if (periodText.isEmpty()) 0f else gap + periodPaint.measureText(periodText)
        val desiredWidth = (textPaint.measureText(timeText) + accentWidth + gap + periodWidth +
            paddingLeft + paddingRight).toInt()
        val desiredHeight = (88 * density).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(resolveSize(desiredWidth, widthMeasureSpec), resolveSize(desiredHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        when (clockStyle) {
            "analog" -> drawAnalog(canvas)
            "dots" -> drawDots(canvas)
            else -> drawDigital(canvas)
        }
    }

    private fun drawAnalog(canvas: Canvas) {
        val size = minOf(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom).coerceAtLeast(1)
        val cx = paddingLeft + (width - paddingLeft - paddingRight) / 2f
        val cy = paddingTop + (height - paddingTop - paddingBottom) / 2f
        val radius = size / 2f - size * 0.035f
        if (clockBackgroundColor != Color.TRANSPARENT) {
            val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = clockBackgroundColor
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius, background)
        }
        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (tick in 0 until 60) {
            val angle = Math.toRadians((tick * 6 - 90).toDouble())
            val major = tick % 5 == 0
            val outer = radius * 0.90f
            val inner = radius * if (major) 0.76f else 0.84f
            handPaint.strokeWidth = size * if (major) 0.018f else 0.007f
            canvas.drawLine(
                cx + kotlin.math.cos(angle).toFloat() * inner,
                cy + kotlin.math.sin(angle).toFloat() * inner,
                cx + kotlin.math.cos(angle).toFloat() * outer,
                cy + kotlin.math.sin(angle).toFloat() * outer,
                handPaint
            )
        }
        val minuteAngle = Math.toRadians((minuteValue * 6 - 90).toDouble())
        val hourAngle = Math.toRadians(((hourValue % 12) * 30 + minuteValue * 0.5 - 90).toDouble())
        handPaint.strokeWidth = size * 0.026f
        canvas.drawLine(cx, cy, cx + kotlin.math.cos(hourAngle).toFloat() * radius * 0.48f,
            cy + kotlin.math.sin(hourAngle).toFloat() * radius * 0.48f, handPaint)
        handPaint.strokeWidth = size * 0.018f
        canvas.drawLine(cx, cy, cx + kotlin.math.cos(minuteAngle).toFloat() * radius * 0.68f,
            cy + kotlin.math.sin(minuteAngle).toFloat() * radius * 0.68f, handPaint)
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, size * 0.025f, centerPaint)
    }

    private fun drawDigital(canvas: Canvas) {
        val contentWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1)
        val contentHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1)
        val density = resources.displayMetrics.density
        textPaint.color = dotColor
        periodPaint.color = dotColor
        val accentWidth = 5f * density
        val gap = 10f * density
        textPaint.textSize = contentHeight * 0.74f
        periodPaint.textSize = contentHeight * 0.20f
        val availableTimeWidth = (contentWidth - accentWidth - gap * 2f -
            if (periodText.isEmpty()) 0f else periodPaint.measureText(periodText)).coerceAtLeast(1f)
        val measuredTimeWidth = textPaint.measureText(timeText)
        if (measuredTimeWidth > availableTimeWidth) {
            val scale = availableTimeWidth / measuredTimeWidth
            textPaint.textSize *= scale
            periodPaint.textSize *= scale
        }
        val periodWidth = if (periodText.isEmpty()) 0f else gap + periodPaint.measureText(periodText)
        val totalWidth = accentWidth + gap + textPaint.measureText(timeText) + periodWidth
        val startX = paddingLeft + ((contentWidth - totalWidth) / 2f).coerceAtLeast(0f)
        val baseline = paddingTop + (contentHeight - (textPaint.descent() + textPaint.ascent())) / 2f
        accentPaint.color = accentColor
        canvas.drawRoundRect(
            RectF(startX, paddingTop + contentHeight * 0.18f,
                startX + accentWidth, paddingTop + contentHeight * 0.82f),
            accentWidth / 2f, accentWidth / 2f, accentPaint
        )
        val timeX = startX + accentWidth + gap
        canvas.drawText(timeText, timeX, baseline, textPaint)
        if (periodText.isNotEmpty()) {
            canvas.drawText(periodText, timeX + textPaint.measureText(timeText) + gap,
                baseline, periodPaint)
        }
    }

    private fun drawDots(canvas: Canvas) {
        dotPaint.color = dotColor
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
                if (value == 'X') canvas.drawCircle(x + column * spacing, y + row * spacing, radius, dotPaint)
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
            '5' to listOf("XXXXX", "X....", "X....", "XXXX.", "....X", "....X", "XXXX."),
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
