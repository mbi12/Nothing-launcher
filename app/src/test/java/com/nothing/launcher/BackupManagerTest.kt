package com.nothing.launcher

import com.nothing.launcher.data.BackupManager
import com.nothing.launcher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    @Test fun visualChoicesRoundTripAndOlderBackupsUseCurrentDefaults() {
        val original = LauncherSettings(
            font = "system",
            dockLabels = true,
            clockStyle = "dots",
            iconStyle = "monochrome",
            homeLabels = false,
            showHomeClock = false,
            wallpaper = "stock"
        )
        val json = BackupManager.settingsToJson(original)
        assertEquals(original, BackupManager.settingsFromJson(json))

        json.remove("clockStyle")
        json.remove("iconStyle")
        json.remove("homeLabels")
        json.remove("showHomeClock")
        val olderBackup = BackupManager.settingsFromJson(json)
        assertEquals(original.copy(
            clockStyle = "analog",
            iconStyle = "original",
            homeLabels = true,
            showHomeClock = true
        ), olderBackup)
    }

    @Test fun unknownVisualValuesAreRejected() {
        val clock = BackupManager.settingsToJson(LauncherSettings())
        clock.put("clockStyle", "unknown")
        assertTrue(runCatching { BackupManager.settingsFromJson(clock) }.isFailure)
        val icons = BackupManager.settingsToJson(LauncherSettings())
        icons.put("iconStyle", "unknown")
        assertTrue(runCatching { BackupManager.settingsFromJson(icons) }.isFailure)
        val wallpaper = BackupManager.settingsToJson(LauncherSettings())
        wallpaper.put("wallpaper", "unknown")
        assertTrue(runCatching { BackupManager.settingsFromJson(wallpaper) }.isFailure)
    }
}
