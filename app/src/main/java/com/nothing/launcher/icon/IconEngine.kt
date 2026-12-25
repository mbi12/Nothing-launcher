package com.nothing.launcher.icon

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import com.nothing.launcher.model.AppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Renders every icon at its exact target pixel size and caches bounded bitmaps.
 * Known apps use hand-designed glyphs; other icons use contrast/alpha sampling with
 * a monogram fallback instead of a blurry bitmap scale or a noisy full-color conversion.
 */
class IconEngine(context: Context) {
    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val main = Handler(Looper.getMainLooper())
    private val maxBytes = (Runtime.getRuntime().maxMemory() / 12L)
        .coerceAtMost(16L * 1024L * 1024L).coerceAtLeast(4L * 1024L * 1024L).toInt()

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    @Volatile private var iconPack: IconPackManager.IconPack? = null

    fun setIconPack(pack: IconPackManager.IconPack?) {
        iconPack = pack
        cache.evictAll()
    }

    fun clear() = cache.evictAll()

    fun invalidatePackage(packageName: String) {
        val keys = cache.snapshot().keys.filter { it.startsWith("$packageName/") }
        keys.forEach { cache.remove(it) }
    }

    fun cached(app: AppEntry, sizePx: Int, dark: Boolean): Bitmap? =
        cache.get(key(app, sizePx, dark))

    fun load(app: AppEntry, sizePx: Int, dark: Boolean, callback: (Bitmap) -> Unit) {
        val cacheKey = key(app, sizePx, dark)
        cache.get(cacheKey)?.let {
            main.post { callback(it) }
            return
        }
        scope.launch {
            val rendered = cache.get(cacheKey) ?: try {
                render(app, sizePx, dark).also { cache.put(cacheKey, it) }
            } catch (_: Throwable) {
                renderMonogram(app.label, sizePx, dark).also { cache.put(cacheKey, it) }
            }
            main.post { callback(rendered) }
        }
    }

    private fun key(app: AppEntry, sizePx: Int, dark: Boolean): String {
        val pack = iconPack
        val drawable = pack?.entries?.get(app.id) ?: pack?.entries?.get(app.packageName)
        return "${app.packageName}/${app.className}/${app.updatedAt}/${app.label}/$sizePx/$dark/${pack?.packageName}/$drawable"
    }

    private fun render(app: AppEntry, sizePx: Int, dark: Boolean): Bitmap {
        val pack = iconPack
        val packDrawableName = pack?.entries?.get(app.id) ?: pack?.entries?.get(app.packageName)
        val packDrawable = if (pack != null && packDrawableName != null) {
            loadPackDrawable(pack.packageName, packDrawableName)
        } else null
        return if (packDrawable != null) {
            renderDrawableDots(packDrawable, app.label, sizePx, dark)
        } else {
            renderDefault(app, sizePx, dark)
        }
    }

    private fun renderDefault(app: AppEntry, sizePx: Int, dark: Boolean): Bitmap {
        val glyph = GlyphLibrary.forApp(app)
        if (glyph != Glyph.OTHER) return renderGlyph(glyph, sizePx, dark)
        val fallback = loadAppIcon(app)
        return if (fallback != null) renderDrawableDots(fallback, app.label, sizePx, dark)
        else renderGlyph(Glyph.OTHER, sizePx, dark)
    }

    private fun loadPackDrawable(packageName: String, name: String): Drawable? = try {
        val resources = pm.getResourcesForApplication(packageName)
        val normalized = name.substringAfterLast(':').substringAfterLast('/')
        val id = resources.getIdentifier(normalized, "drawable", packageName)
            .takeIf { it != 0 } ?: resources.getIdentifier(normalized, "mipmap", packageName)
        if (id == 0) null else resources.getDrawable(id, appContext.theme)
    } catch (_: Throwable) { null }

    private fun loadAppIcon(app: AppEntry): Drawable? = try {
        pm.getActivityIcon(app.component)
    } catch (_: Throwable) {
        try { pm.getApplicationIcon(app.packageName) } catch (_: Throwable) { null }
    }

    fun renderGlyph(glyph: Glyph, sizePx: Int, dark: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.WHITE else Color.BLACK
            style = Paint.Style.FILL
        }
        val cell = sizePx / 9f
        val offset = cell
        val radius = cell * 0.23f
        glyph.rows.forEachIndexed { row, line ->
            line.forEachIndexed { column, char ->
                if (char == 'X') {
                    canvas.drawCircle(offset + column * cell + cell / 2f,
                        offset + row * cell + cell / 2f, radius, paint)
                }
            }
        }
        return bitmap
    }

    private fun renderDrawableDots(drawable: Drawable, label: String, sizePx: Int, dark: Boolean): Bitmap {
        val source = drawableToBitmap(drawable)
        val sampled = sample(source, 11)
        val coverage = sampled.count { it } / (sampled.size.toFloat())
        return if (coverage < 0.035f || coverage > 0.72f) {
            renderMonogram(label, sizePx, dark)
        } else {
            dotsFromMask(sampled, 11, sizePx, dark)
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val copy = drawable.mutate()
        copy.setBounds(0, 0, size, size)
        copy.draw(canvas)
        return bitmap
    }

    /** True means "ink". Transparent icons use alpha; opaque icons use corner contrast. */
    private fun sample(source: Bitmap, grid: Int): BooleanArray {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val corners = listOf(pixels[0], pixels[width - 1], pixels[(height - 1) * width], pixels.last())
        val bgAlpha = corners.sumOf { Color.alpha(it) } / (4f * 255f)
        val bgLuma = corners.sumOf {
            val c = ColorUtils.setAlphaComponent(it, 255)
            (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
        } / 4.0
        val result = BooleanArray(grid * grid)
        for (gy in 0 until grid) {
            for (gx in 0 until grid) {
                val x0 = gx * width / grid
                val x1 = (gx + 1) * width / grid
                val y0 = gy * height / grid
                val y1 = (gy + 1) * height / grid
                var ink = 0f
                var count = 0
                for (y in y0 until y1) {
                    for (x in x0 until x1) {
                        val color = pixels[y * width + x]
                        val alpha = Color.alpha(color) / 255f
                        val luma = (0.299 * Color.red(color) + 0.587 * Color.green(color) +
                            0.114 * Color.blue(color)) / 255.0
                        ink += if (bgAlpha < 0.20f) alpha else (abs(luma - bgLuma) * 2.2f).toFloat() * alpha
                        count++
                    }
                }
                result[gy * grid + gx] = count > 0 && ink / count > 0.20f
            }
        }
        return result
    }

    private fun renderMonogram(label: String, sizePx: Int, dark: Boolean): Bitmap {
        val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val source = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 96f
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val y = 64f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(initial, 64f, y, paint)
        return dotsFromMask(sample(source, 9), 9, sizePx, dark)
    }

    private fun dotsFromMask(mask: BooleanArray, grid: Int, sizePx: Int, dark: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.WHITE else Color.BLACK
        }
        val cell = sizePx / (grid + 2).toFloat()
        val radius = cell * 0.25f
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                if (mask[y * grid + x]) {
                    canvas.drawCircle(cell * (x + 1.5f), cell * (y + 1.5f), radius, paint)
                }
            }
        }
        return bitmap
    }
}
