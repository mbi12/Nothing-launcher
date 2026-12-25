package com.nothing.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.model.AppEntry

/** ImageView that binds exact-size, asynchronously cached dot icons without stale recycling. */
class DotIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    fun bind(app: AppEntry, engine: IconEngine, sizePx: Int, dark: Boolean) {
        val requestKey = "${app.id}/${app.updatedAt}/$sizePx/$dark/${engine.cached(app, sizePx, dark)}"
        tag = requestKey
        contentDescription = app.label
        ensureSize(sizePx)
        val cached = engine.cached(app, sizePx, dark)
        if (cached != null) {
            setImageBitmap(cached)
        } else {
            setImageDrawable(null)
            engine.load(app, sizePx, dark) { bitmap: Bitmap ->
                if (tag == requestKey) setImageBitmap(bitmap)
            }
        }
    }

    fun showEmpty(sizePx: Int) {
        tag = "empty"
        ensureSize(sizePx)
        setImageDrawable(null)
        contentDescription = null
    }

    private fun ensureSize(sizePx: Int) {
        val params = layoutParams
        if (params != null && (params.width != sizePx || params.height != sizePx)) {
            params.width = sizePx
            params.height = sizePx
            layoutParams = params
        }
    }
}
