package com.nothing.launcher.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import kotlin.math.cos
import kotlin.math.sin

/**
 * Circular artwork for the Nothing OS-inspired home. Original installed artwork remains the
 * default; monochrome is an optional grayscale treatment, with geometric/monogram fallbacks.
 */
object SolidIconRenderer {
    fun render(glyph: Glyph, sizePx: Int, dark: Boolean): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, size, dark)
        val stroke = iconPaint(size, dark, Paint.Style.STROKE)
        val fill = iconPaint(size, dark, Paint.Style.FILL)
        val u = size / 100f
        when (glyph) {
            Glyph.PHONE -> {
                canvas.drawRoundRect(RectF(35 * u, 18 * u, 65 * u, 82 * u), 7 * u, 7 * u, stroke)
                canvas.drawLine(44 * u, 27 * u, 56 * u, 27 * u, stroke)
                canvas.drawLine(45 * u, 72 * u, 55 * u, 72 * u, stroke)
            }
            Glyph.MESSAGES -> {
                canvas.drawRoundRect(RectF(20 * u, 26 * u, 80 * u, 69 * u), 9 * u, 9 * u, stroke)
                val tail = Path().apply {
                    moveTo(35 * u, 68 * u); lineTo(29 * u, 82 * u); lineTo(49 * u, 69 * u)
                }
                canvas.drawPath(tail, stroke)
                canvas.drawLine(31 * u, 41 * u, 69 * u, 41 * u, stroke)
                canvas.drawLine(31 * u, 53 * u, 59 * u, 53 * u, stroke)
            }
            Glyph.BROWSER -> {
                canvas.drawCircle(50 * u, 50 * u, 28 * u, stroke)
                canvas.drawLine(22 * u, 50 * u, 78 * u, 50 * u, stroke)
                canvas.drawLine(50 * u, 22 * u, 50 * u, 78 * u, stroke)
                canvas.drawArc(RectF(35 * u, 22 * u, 65 * u, 78 * u), 0f, 360f, false, stroke)
                canvas.drawArc(RectF(22 * u, 37 * u, 78 * u, 63 * u), 0f, 360f, false, stroke)
            }
            Glyph.CAMERA -> {
                canvas.drawRoundRect(RectF(18 * u, 35 * u, 82 * u, 75 * u), 8 * u, 8 * u, stroke)
                val top = Path().apply {
                    moveTo(36 * u, 35 * u); lineTo(42 * u, 25 * u); lineTo(59 * u, 25 * u); lineTo(65 * u, 35 * u)
                }
                canvas.drawPath(top, stroke)
                canvas.drawCircle(50 * u, 55 * u, 13 * u, stroke)
                canvas.drawCircle(50 * u, 55 * u, 5 * u, fill)
                canvas.drawCircle(69 * u, 44 * u, 2.5f * u, fill)
            }
            Glyph.GALLERY -> {
                canvas.drawRoundRect(RectF(20 * u, 23 * u, 80 * u, 77 * u), 7 * u, 7 * u, stroke)
                canvas.drawCircle(37 * u, 39 * u, 5 * u, stroke)
                val mountains = Path().apply {
                    moveTo(25 * u, 69 * u); lineTo(42 * u, 49 * u); lineTo(53 * u, 60 * u);
                    lineTo(62 * u, 51 * u); lineTo(75 * u, 69 * u)
                }
                canvas.drawPath(mountains, stroke)
            }
            Glyph.SETTINGS -> {
                canvas.drawCircle(50 * u, 50 * u, 14 * u, stroke)
                canvas.drawCircle(50 * u, 50 * u, 5 * u, fill)
                for (index in 0 until 8) {
                    val angle = index * Math.PI / 4.0
                    val x1 = (50 + cos(angle) * 23).toFloat() * u
                    val y1 = (50 + sin(angle) * 23).toFloat() * u
                    val x2 = (50 + cos(angle) * 34).toFloat() * u
                    val y2 = (50 + sin(angle) * 34).toFloat() * u
                    canvas.drawLine(x1, y1, x2, y2, stroke)
                }
            }
            Glyph.FILES -> {
                val folder = Path().apply {
                    moveTo(20 * u, 31 * u); lineTo(42 * u, 31 * u); lineTo(49 * u, 39 * u);
                    lineTo(80 * u, 39 * u); lineTo(80 * u, 75 * u); lineTo(20 * u, 75 * u); close()
                }
                canvas.drawPath(folder, stroke)
                canvas.drawLine(21 * u, 47 * u, 79 * u, 47 * u, stroke)
            }
            Glyph.CALCULATOR -> {
                canvas.drawRoundRect(RectF(27 * u, 18 * u, 73 * u, 82 * u), 6 * u, 6 * u, stroke)
                canvas.drawLine(28 * u, 35 * u, 72 * u, 35 * u, stroke)
                for (row in 0 until 3) {
                    for (column in 0 until 3) {
                        val left = (36 + column * 15) * u
                        val top = (44 + row * 11) * u
                        canvas.drawRect(left, top, left + 5 * u, top + 5 * u, fill)
                    }
                }
            }
            Glyph.CALENDAR -> {
                canvas.drawRoundRect(RectF(22 * u, 26 * u, 78 * u, 78 * u), 6 * u, 6 * u, stroke)
                canvas.drawLine(23 * u, 41 * u, 77 * u, 41 * u, stroke)
                canvas.drawLine(35 * u, 19 * u, 35 * u, 32 * u, stroke)
                canvas.drawLine(65 * u, 19 * u, 65 * u, 32 * u, stroke)
                for (row in 0 until 2) {
                    for (column in 0 until 4) {
                        val left = (32 + column * 11) * u
                        val top = (50 + row * 11) * u
                        canvas.drawRect(left, top, left + 4 * u, top + 4 * u, fill)
                    }
                }
            }
            Glyph.CLOCK -> {
                canvas.drawCircle(50 * u, 50 * u, 29 * u, stroke)
                canvas.drawLine(50 * u, 50 * u, 50 * u, 31 * u, stroke)
                canvas.drawLine(50 * u, 50 * u, 65 * u, 59 * u, stroke)
                canvas.drawCircle(50 * u, 50 * u, 3 * u, fill)
            }
            Glyph.MUSIC -> {
                val notes = Path().apply {
                    moveTo(42 * u, 66 * u); lineTo(42 * u, 27 * u); lineTo(72 * u, 21 * u); lineTo(72 * u, 59 * u)
                    moveTo(42 * u, 36 * u); lineTo(72 * u, 30 * u)
                }
                canvas.drawPath(notes, stroke)
                canvas.drawCircle(33 * u, 68 * u, 9 * u, stroke)
                canvas.drawCircle(63 * u, 61 * u, 9 * u, stroke)
            }
            Glyph.VIDEO -> {
                canvas.drawRoundRect(RectF(17 * u, 30 * u, 67 * u, 70 * u), 7 * u, 7 * u, stroke)
                val play = Path().apply {
                    moveTo(73 * u, 39 * u); lineTo(86 * u, 50 * u); lineTo(73 * u, 61 * u); close()
                }
                canvas.drawPath(play, stroke)
                canvas.drawLine(29 * u, 42 * u, 54 * u, 42 * u, stroke)
                canvas.drawLine(29 * u, 58 * u, 54 * u, 58 * u, stroke)
            }
            Glyph.MAPS -> {
                val pin = Path().apply {
                    moveTo(50 * u, 84 * u)
                    cubicTo(43 * u, 69 * u, 27 * u, 58 * u, 27 * u, 42 * u)
                    cubicTo(27 * u, 27 * u, 37 * u, 17 * u, 50 * u, 17 * u)
                    cubicTo(63 * u, 17 * u, 73 * u, 27 * u, 73 * u, 42 * u)
                    cubicTo(73 * u, 58 * u, 57 * u, 69 * u, 50 * u, 84 * u)
                    close()
                }
                canvas.drawPath(pin, stroke)
                canvas.drawCircle(50 * u, 42 * u, 11 * u, stroke)
            }
            Glyph.EMAIL -> {
                canvas.drawRoundRect(RectF(18 * u, 29 * u, 82 * u, 72 * u), 5 * u, 5 * u, stroke)
                val flap = Path().apply {
                    moveTo(21 * u, 33 * u); lineTo(50 * u, 54 * u); lineTo(79 * u, 33 * u)
                    moveTo(21 * u, 68 * u); lineTo(40 * u, 49 * u)
                    moveTo(79 * u, 68 * u); lineTo(60 * u, 49 * u)
                }
                canvas.drawPath(flap, stroke)
            }
            Glyph.SOCIAL -> {
                canvas.drawCircle(37 * u, 36 * u, 11 * u, stroke)
                canvas.drawCircle(66 * u, 39 * u, 8 * u, stroke)
                val people = Path().apply {
                    moveTo(17 * u, 75 * u); cubicTo(17 * u, 54 * u, 57 * u, 54 * u, 57 * u, 75 * u)
                    moveTo(55 * u, 73 * u); cubicTo(55 * u, 57 * u, 84 * u, 57 * u, 84 * u, 73 * u)
                }
                canvas.drawPath(people, stroke)
            }
            Glyph.OTHER -> drawMonogram(canvas, "?", size, dark)
        }
        return bitmap
    }

    fun monogram(label: String, sizePx: Int, dark: Boolean): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, size, dark)
        val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        drawMonogram(canvas, initial, size, dark)
        return bitmap
    }

    /** Preserve recognizable artwork inside a circle; optional monochrome keeps its shapes. */
    fun drawable(drawable: Drawable, sizePx: Int, dark: Boolean, monochrome: Boolean = false): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, size, dark)
        val source = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val sourceCanvas = Canvas(source)
        val copy = drawable.mutate()
        copy.setBounds(0, 0, 128, 128)
        copy.draw(sourceCanvas)
        val inset = size * 0.14f
        val destination = RectF(inset, inset, size - inset, size - inset)
        val clip = Path().apply {
            addCircle(size / 2f, size / 2f, size / 2f - inset, Path.Direction.CW)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (monochrome) {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(source, null, destination, paint)
        canvas.restore()
        source.recycle()
        return bitmap
    }

    private fun drawBackground(canvas: Canvas, size: Int, dark: Boolean) {
        val inset = size * 0.025f
        val radius = size / 2f - inset
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.rgb(24, 24, 24) else Color.rgb(248, 248, 248)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size / 2f, size / 2f, radius, background)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.rgb(62, 62, 62) else Color.rgb(214, 214, 214)
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.009f).coerceAtLeast(1f)
        }
        canvas.drawCircle(size / 2f, size / 2f, radius, border)
    }

    private fun iconPaint(size: Int, dark: Boolean, style: Paint.Style) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) Color.WHITE else Color.BLACK
        this.style = style
        strokeWidth = (size * 0.052f).coerceAtLeast(1f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun drawMonogram(canvas: Canvas, value: String, size: Int, dark: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.WHITE else Color.BLACK
            textSize = size * 0.42f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val baseline = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(value, size / 2f, baseline, paint)
    }
}
