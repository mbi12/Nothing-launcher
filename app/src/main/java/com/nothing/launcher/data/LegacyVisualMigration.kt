package com.nothing.launcher.data

/** Pure, testable policy for one-time transitions to the Nothing OS 3-inspired defaults. */
internal object LegacyVisualMigration {
    const val VERSION = 2

    data class Defaults(
        val font: String,
        val dockLabels: Boolean,
        val clockStyle: String,
        val wallpaper: String,
        val iconStyle: String,
        val homeLabels: Boolean,
        val showHomeClock: Boolean
    )

    /**
     * Migrate only complete former default combinations, never partial or explicit custom choices.
     * Version 1 was the rejected digital/plain direction; version 2 is the selected OS 3-inspired
     * analog/stock direction. Writing [VERSION] with the next settings transaction makes it one-time.
     */
    fun defaults(
        storedVersion: Int,
        storedFont: String?,
        storedDockLabels: Boolean?,
        storedClockStyle: String?,
        storedWallpaper: String? = null,
        storedIconStyle: String? = null,
        storedHomeLabels: Boolean? = null,
        storedShowHomeClock: Boolean? = null
    ): Defaults {
        val newChoicesAbsent = storedIconStyle == null && storedHomeLabels == null && storedShowHomeClock == null
        val originalDefaults = storedVersion < 1 && storedFont == "doto" &&
            storedDockLabels == false && storedClockStyle == null &&
            (storedWallpaper == null || storedWallpaper == "plain") && newChoicesAbsent
        val digitalDefaults = storedVersion == 1 && storedFont == "system" &&
            storedDockLabels == true && storedClockStyle == "solid" && storedWallpaper == "plain" &&
            newChoicesAbsent
        val migrate = originalDefaults || digitalDefaults
        return Defaults(
            font = if (migrate) "system" else storedFont ?: "system",
            dockLabels = if (migrate) true else storedDockLabels ?: true,
            clockStyle = if (migrate) "analog" else storedClockStyle ?: "analog",
            wallpaper = if (migrate) "stock" else storedWallpaper ?: "stock",
            iconStyle = if (migrate) "original" else storedIconStyle ?: "original",
            homeLabels = if (migrate) true else storedHomeLabels ?: true,
            showHomeClock = if (migrate) true else storedShowHomeClock ?: true
        )
    }
}
