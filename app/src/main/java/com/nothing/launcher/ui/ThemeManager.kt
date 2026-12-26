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

/** Central Nothing OS-inspired theme, wallpaper, inset and typeface application. */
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

    /** Nothing's red is not used as a permanent launcher accent. */
    fun accent(settings: LauncherSettings): Int =
        if (settings.darkTheme) Color.rgb(214, 214, 214) else Color.rgb(48, 48, 48)

    fun homeLabelColor(settings: LauncherSettings): Int =
        if (settings.wallpaper == "stock" || settings.darkTheme) Color.WHITE else Color.BLACK

    fun homeIconDark(settings: LauncherSettings): Boolean =
        if (settings.wallpaper == "stock") false else settings.darkTheme

    fun homeSurfaceColor(settings: LauncherSettings): Int = when {
        settings.wallpaper == "stock" -> Color.rgb(248, 248, 248)
        settings.darkTheme -> Color.rgb(24, 24, 24)
        else -> Color.rgb(248, 248, 248)
    }

    fun homeOnSurfaceColor(settings: LauncherSettings): Int =
        if (settings.wallpaper == "stock" || !settings.darkTheme) Color.rgb(20, 20, 20) else Color.WHITE

    fun applyMain(activity: Activity, settings: LauncherSettings) {
        val root = activity.findViewById<View>(R.id.root) ?: return
        val home = activity.findViewById<View>(R.id.homeContainer)
        val image = activity.findViewById<ImageView>(R.id.wallpaperImage)
        val scrim = activity.findViewById<View>(R.id.wallpaperScrim)
        val foreground = if (settings.darkTheme) Color.WHITE else Color.BLACK
        val onSurface = homeOnSurfaceColor(settings)
        val onSurfaceSecondary = if (onSurface == Color.WHITE) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
        val window = activity.window
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !settings.darkTheme && settings.wallpaper != "stock"
            isAppearanceLightNavigationBars = !settings.darkTheme && settings.wallpaper != "stock"
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = if (settings.wallpaper in setOf("stock", "system", "custom")) {
            Color.TRANSPARENT
        } else if (settings.darkTheme) Color.BLACK else Color.WHITE

        activity.findViewById<TextView>(R.id.dateText)?.setTextColor(onSurface)
        activity.findViewById<TextView>(R.id.dateDayText)?.setTextColor(onSurface)
        activity.findViewById<TextView>(R.id.weatherText)?.setTextColor(onSurfaceSecondary)
        activity.findViewById<TextView>(R.id.settingsLink)?.setTextColor(homeLabelColor(settings))
        activity.findViewById<TextView>(R.id.drawerHandle)?.setTextColor(onSurfaceSecondary)
        activity.findViewById<TextView>(R.id.trashZone)?.setTextColor(homeLabelColor(settings))
        activity.findViewById<View>(R.id.dateCard)?.setBackgroundResource(
            if (settings.wallpaper == "stock" || !settings.darkTheme) R.drawable.bg_date_card else R.drawable.bg_date_card_dark
        )
        activity.findViewById<View>(R.id.drawerContainer)?.setBackgroundColor(if (settings.darkTheme) Color.BLACK else Color.WHITE)
        activity.findViewById<View>(R.id.dockRecycler)?.setBackgroundColor(Color.TRANSPARENT)
        activity.findViewById<View>(R.id.drawerHandle)?.setBackgroundResource(
            if (settings.wallpaper == "stock" || !settings.darkTheme) R.drawable.bg_search_pill else R.drawable.bg_search_pill_dark
        )
        listOf(R.id.btnAddShortcut, R.id.btnAddWidget, R.id.btnAddPage, R.id.btnRemovePage,
            R.id.btnMovePageLeft, R.id.btnMovePageRight).forEach { id ->
            activity.findViewById<TextView>(id)?.setTextColor(homeLabelColor(settings))
        }
        activity.findViewById<TextView>(R.id.btnDoneEdit)?.setTextColor(accent(settings))
        activity.findViewById<DotMatrixClockView>(R.id.clockView)?.apply {
            dotColor = if (settings.wallpaper == "stock") Color.rgb(20, 20, 20) else foreground
            accentColor = if (settings.wallpaper == "stock") Color.rgb(130, 130, 130) else accent(settings)
            clockBackgroundColor = homeSurfaceColor(settings)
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
                scrim?.setBackgroundColor(if (settings.darkTheme) 0x55000000 else 0x55FFFFFF)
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
                    settings.wallpaper == "stock" -> R.drawable.wallpaper_stock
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
