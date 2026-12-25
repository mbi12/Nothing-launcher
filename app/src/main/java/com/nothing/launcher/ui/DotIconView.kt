package com.nothing.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatImageView
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.model.AppEntry

/** ImageView that binds exact-size, asynchronously cached app icons without stale recycling. */
class DotIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {
    private var generation = 0L

    fun bind(app: AppEntry, engine: IconEngine, sizePx: Int, dark: Boolean) {
        val request = ++generation
        val safeSize = sizePx.coerceAtLeast(1)
        val requestKey = "${app.id}/${app.updatedAt}/$safeSize/$dark"
        tag = requestKey
        contentDescription = app.label
        ensureSize(safeSize)
        val cached = engine.cached(app, safeSize, dark)
        if (cached != null) {
            setImageBitmap(cached)
        } else {
            // Clear first: a recycled ImageView must never show its previous app's bitmap.
            setImageDrawable(null)
            engine.load(app, safeSize, dark) { bitmap: Bitmap ->
                if (generation == request && tag == requestKey) setImageBitmap(bitmap)
            }
        }
    }

    fun showEmpty(sizePx: Int) {
        generation++
        tag = "empty"
        ensureSize(sizePx.coerceAtLeast(1))
        setImageDrawable(null)
        contentDescription = null
    }

    override fun onDetachedFromWindow() {
        // Invalidate callbacks even if this view is temporarily detached without recycling.
        generation++
        super.onDetachedFromWindow()
    }

    private fun ensureSize(sizePx: Int) {
        val existing = layoutParams
        if (existing == null) {
            layoutParams = ViewGroup.LayoutParams(sizePx, sizePx)
            return
        }
        if (existing.width != sizePx || existing.height != sizePx) {
            existing.width = sizePx
            existing.height = sizePx
            layoutParams = existing
        }
    }
}
