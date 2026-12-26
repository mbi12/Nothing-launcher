package com.nothing.launcher.icon

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import com.nothing.launcher.model.AppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Exact-size, bounded icon cache with recognizable app artwork.
 * Installed icons and icon packs are kept intact; geometric/monogram artwork is only a fallback.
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
    @Volatile private var iconStyle: String = "original"

    fun setIconStyle(style: String) {
        val normalized = if (style == "monochrome") "monochrome" else "original"
        if (iconStyle != normalized) {
            iconStyle = normalized
            cache.evictAll()
        }
    }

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
        val safeSize = sizePx.coerceAtLeast(1)
        val cacheKey = key(app, safeSize, dark)
        cache.get(cacheKey)?.let {
            main.post { callback(it) }
            return
        }
        scope.launch {
            val rendered = cache.get(cacheKey) ?: try {
                render(app, safeSize, dark).also { cache.put(cacheKey, it) }
            } catch (_: Throwable) {
                renderMonogram(app.label, safeSize, dark).also { cache.put(cacheKey, it) }
            }
            main.post { callback(rendered) }
        }
    }

    private fun key(app: AppEntry, sizePx: Int, dark: Boolean): String {
        val pack = iconPack
        val drawable = pack?.entries?.get(app.id) ?: pack?.entries?.get(app.packageName)
        // Keep the package prefix stable so package removal/update invalidation still works.
        return "${app.packageName}/${app.className}/${app.updatedAt}/${app.label}/$sizePx/$dark/$iconStyle/circle-v3/${pack?.packageName}/$drawable"
    }

    private fun render(app: AppEntry, sizePx: Int, dark: Boolean): Bitmap {
        val pack = iconPack
        val packDrawableName = pack?.entries?.get(app.id) ?: pack?.entries?.get(app.packageName)
        val packDrawable = if (pack != null && packDrawableName != null) {
            loadPackDrawable(pack.packageName, packDrawableName)
        } else null
        return if (packDrawable != null) {
            try { SolidIconRenderer.drawable(packDrawable, sizePx, dark, iconStyle == "monochrome") }
            catch (_: Throwable) { renderDefault(app, sizePx, dark) }
        } else {
            renderDefault(app, sizePx, dark)
        }
    }

    private fun renderDefault(app: AppEntry, sizePx: Int, dark: Boolean): Bitmap {
        // Real artwork is the primary default: category glyphs must not erase app identity.
        val artwork = loadAppIcon(app)
        if (artwork != null) {
            try { return SolidIconRenderer.drawable(artwork, sizePx, dark, iconStyle == "monochrome") }
            catch (_: Throwable) { /* use the safe geometric/monogram fallback below */ }
        }
        val glyph = GlyphLibrary.forApp(app)
        return if (glyph != Glyph.OTHER) renderGlyph(glyph, sizePx, dark)
        else renderMonogram(app.label, sizePx, dark)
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

    fun renderGlyph(glyph: Glyph, sizePx: Int, dark: Boolean): Bitmap =
        SolidIconRenderer.render(glyph, sizePx.coerceAtLeast(1), dark)

    private fun renderMonogram(label: String, sizePx: Int, dark: Boolean): Bitmap =
        SolidIconRenderer.monogram(label, sizePx.coerceAtLeast(1), dark)
}
