package com.nothing.launcher.data

/** Immutable snapshot; every change is persisted and observed by the UI. */
data class LauncherSettings(
    val iconSizeDp: Int = 56,
    val homeColumns: Int = 4,
    val homeRows: Int = 4,
    val drawerColumns: Int = 4,
    val dockCount: Int = 5,
    val dockLabels: Boolean = false,
    val clock24Hour: Boolean = true,
    val dateFormat: String = "EEE, d MMM",
    val font: String = "doto",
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
    val onboardingComplete: Boolean = false
)
