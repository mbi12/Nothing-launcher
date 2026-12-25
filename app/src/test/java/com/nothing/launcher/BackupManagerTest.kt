package com.nothing.launcher

import com.nothing.launcher.data.BackupManager
import com.nothing.launcher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    @Test fun clockStyleRoundTripsAndOlderBackupsDefaultToDigital() {
        val original = LauncherSettings(
            font = "system",
            dockLabels = true,
            clockStyle = "dots"
        )
        val json = BackupManager.settingsToJson(original)
        assertEquals(original, BackupManager.settingsFromJson(json))

        json.remove("clockStyle")
        val olderBackup = BackupManager.settingsFromJson(json)
        assertEquals(original.copy(clockStyle = "solid"), olderBackup)
    }

    @Test fun unknownClockStyleIsRejected() {
        val json = BackupManager.settingsToJson(LauncherSettings())
        json.put("clockStyle", "unknown")
        assertTrue(runCatching { BackupManager.settingsFromJson(json) }.isFailure)
    }
}
