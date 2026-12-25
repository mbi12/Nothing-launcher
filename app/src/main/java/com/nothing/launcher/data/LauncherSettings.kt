package com.nothing.launcher.data

/** Immutable snapshot; every change is persisted and observed by the UI. */
data class LauncherSettings(
    val iconSizeDp: Int = 56,
    val homeColumns: Int = 4,
    val homeRows: Int = 4,
    val drawerColumns: Int = 4,
    val dockCount: Int = 5,
    val dockLabels: Boolean = true,
    val clock24Hour: Boolean = true,
    val dateFormat: String = "EEE, d MMM",
    val font: String = "system",
    val darkTheme: Boolean = true,
    val wallpaper: String = "plain",
    val wallpaperUri: String? = null,
    val drawerSort: Boolean = true,
    val animationSpeed: Int = 1,
    val swipeUp: Boolean = true,
    val swipeDown: Boolean = false,
    val doubleTapLock: Boolean = false,
    val doubleTapApp: Boolean = false,
    val doubleTapComponent: String? = null,
    val pinchEdit: Boolean = true,
    val hiddenPackages: Set<String> = emptySet(),
    val iconPack: String = "",
    val showWeather: Boolean = false,
    val onboardingComplete: Boolean = false,
    val clockStyle: String = "solid"
) {
    /** Defensive bounds for values read from disk; backup import validates before this. */
    fun sanitized(): LauncherSettings = copy(
        iconSizeDp = iconSizeDp.coerceIn(40, 80),
        homeColumns = homeColumns.coerceIn(3, 6),
        homeRows = homeRows.coerceIn(3, 6),
        drawerColumns = drawerColumns.coerceIn(3, 6),
        dockCount = dockCount.coerceIn(4, 5),
        dateFormat = dateFormat.takeIf { it.isNotBlank() && it.length <= 64 } ?: "EEE, d MMM",
        font = if (font == "doto") "doto" else "system",
        clockStyle = if (clockStyle == "dots") "dots" else "solid",
        wallpaper = if (wallpaper in setOf("plain", "dots", "grid", "system", "custom")) wallpaper else "plain",
        animationSpeed = animationSpeed.coerceIn(0, 2),
        hiddenPackages = hiddenPackages.filter { it.isNotBlank() }.toSet(),
        doubleTapComponent = doubleTapComponent?.takeIf { it.isNotBlank() }
    )
}
