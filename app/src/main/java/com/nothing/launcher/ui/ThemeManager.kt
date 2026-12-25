package com.nothing.launcher.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.WindowCompat
import com.nothing.launcher.R
import com.nothing.launcher.data.LauncherSettings

/** Central monochrome theme, wallpaper, inset and typeface application. */
object ThemeManager {
    private var doto: Typeface? = null

    fun typeface(context: android.content.Context, settings: LauncherSettings): Typeface {
        if (settings.font != "doto") return Typeface.SANS_SERIF
        if (doto == null) {
            doto = try {
                Typeface.createFromAsset(context.assets, "fonts/Doto-Variable.ttf")
            } catch (_: Throwable) { Typeface.SANS_SERIF }
        }
        return doto ?: Typeface.SANS_SERIF
    }

    fun accent(settings: LauncherSettings): Int =
        if (settings.darkTheme) Color.rgb(215, 25, 33) else Color.rgb(190, 20, 30)

    fun applyMain(activity: Activity, settings: LauncherSettings) {
        val root = activity.findViewById<View>(R.id.root) ?: return
        val home = activity.findViewById<View>(R.id.homeContainer)
        val image = activity.findViewById<ImageView>(R.id.wallpaperImage)
        val scrim = activity.findViewById<View>(R.id.wallpaperScrim)
        val foreground = if (settings.darkTheme) Color.WHITE else Color.BLACK
        val secondary = if (settings.darkTheme) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
        val window = activity.window
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !settings.darkTheme
            isAppearanceLightNavigationBars = !settings.darkTheme
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = if (settings.darkTheme) Color.BLACK else Color.WHITE

        activity.findViewById<TextView>(R.id.dateText)?.setTextColor(foreground)
        activity.findViewById<TextView>(R.id.weatherText)?.setTextColor(secondary)
        activity.findViewById<TextView>(R.id.settingsLink)?.setTextColor(accent(settings))
        activity.findViewById<TextView>(R.id.drawerHandle)?.setTextColor(foreground)
        activity.findViewById<TextView>(R.id.trashZone)?.setTextColor(secondary)
        activity.findViewById<View>(R.id.drawerContainer)?.setBackgroundColor(if (settings.darkTheme) Color.BLACK else Color.WHITE)
        activity.findViewById<View>(R.id.dockRecycler)?.setBackgroundResource(
            if (settings.darkTheme) R.drawable.bg_dock else R.drawable.bg_dock_light
        )
        activity.findViewById<View>(R.id.drawerHandle)?.setBackgroundResource(
            if (settings.darkTheme) R.drawable.bg_handle else R.drawable.bg_handle_light
        )
        listOf(R.id.btnAddShortcut, R.id.btnAddWidget, R.id.btnAddPage, R.id.btnRemovePage,
            R.id.btnMovePageLeft, R.id.btnMovePageRight).forEach { id ->
            activity.findViewById<TextView>(id)?.setTextColor(foreground)
        }
        activity.findViewById<TextView>(R.id.btnDoneEdit)?.setTextColor(accent(settings))
        activity.findViewById<DotMatrixClockView>(R.id.clockView)?.apply {
            dotColor = foreground
            accentColor = accent(settings)
            clockStyle = settings.clockStyle
        }

        when (settings.wallpaper) {
            "system" -> {
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                root.background = ColorDrawable(Color.TRANSPARENT)
                home?.background = ColorDrawable(Color.TRANSPARENT)
                image?.visibility = View.GONE
                scrim?.visibility = View.GONE
            }
            "custom" -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                root.background = ColorDrawable(if (settings.darkTheme) Color.BLACK else Color.WHITE)
                home?.background = ColorDrawable(Color.TRANSPARENT)
                image?.visibility = View.VISIBLE
                scrim?.visibility = View.VISIBLE
                scrim?.setBackgroundColor(if (settings.darkTheme) 0x99000000.toInt() else 0x99FFFFFF.toInt())
                try {
                    image?.setImageURI(Uri.parse(settings.wallpaperUri ?: ""))
                    if (image?.drawable == null) image?.visibility = View.GONE
                } catch (_: Throwable) {
                    image?.visibility = View.GONE
                }
            }
            else -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                image?.visibility = View.GONE
                scrim?.visibility = View.GONE
                home?.background = null
                val resource = when {
                    settings.wallpaper == "dots" && settings.darkTheme -> R.drawable.wallpaper_dots
                    settings.wallpaper == "grid" && settings.darkTheme -> R.drawable.wallpaper_grid
                    settings.wallpaper == "dots" -> R.drawable.wallpaper_dots_light
                    settings.wallpaper == "grid" -> R.drawable.wallpaper_grid_light
                    else -> if (settings.darkTheme) R.drawable.wallpaper_plain else R.drawable.wallpaper_plain_light
                }
                root.setBackgroundResource(resource)
            }
        }
    }

    fun colors(settings: LauncherSettings): Triple<Int, Int, Int> {
        return if (settings.darkTheme) Triple(Color.WHITE, Color.rgb(158, 158, 158), Color.rgb(42, 42, 42))
        else Triple(Color.BLACK, Color.rgb(80, 80, 80), Color.rgb(224, 224, 224))
    }
}
