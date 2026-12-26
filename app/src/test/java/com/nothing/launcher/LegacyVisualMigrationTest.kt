package com.nothing.launcher

import com.nothing.launcher.data.LegacyVisualMigration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyVisualMigrationTest {
    @Test fun exactOriginalDefaultsMoveToOs3Visuals() {
        val result = LegacyVisualMigration.defaults(0, "doto", false, null, "plain")
        assertEquals("system", result.font)
        assertTrue(result.dockLabels)
        assertEquals("analog", result.clockStyle)
        assertEquals("stock", result.wallpaper)
        assertEquals("original", result.iconStyle)
        assertTrue(result.homeLabels)
        assertTrue(result.showHomeClock)
    }

    @Test fun exactRejectedDigitalDefaultsMoveToOs3Visuals() {
        val result = LegacyVisualMigration.defaults(1, "system", true, "solid", "plain")
        assertEquals("analog", result.clockStyle)
        assertEquals("stock", result.wallpaper)
        assertEquals("original", result.iconStyle)
    }

    @Test fun savedVersionPreservesLaterChoices() {
        val result = LegacyVisualMigration.defaults(
            LegacyVisualMigration.VERSION, "doto", false, "dots", "custom",
            "monochrome", false, false
        )
        assertEquals("doto", result.font)
        assertFalse(result.dockLabels)
        assertEquals("dots", result.clockStyle)
        assertEquals("custom", result.wallpaper)
        assertEquals("monochrome", result.iconStyle)
        assertFalse(result.homeLabels)
        assertFalse(result.showHomeClock)
    }

    @Test fun partialLegacyValuesAreNotOverwritten() {
        val dotoChoice = LegacyVisualMigration.defaults(0, "doto", true, null, "plain")
        assertEquals("doto", dotoChoice.font)
        assertTrue(dotoChoice.dockLabels)
        assertEquals("plain", dotoChoice.wallpaper)
        val hiddenLabelChoice = LegacyVisualMigration.defaults(0, "system", false, null, "plain")
        assertEquals("system", hiddenLabelChoice.font)
        assertFalse(hiddenLabelChoice.dockLabels)
        assertEquals("plain", hiddenLabelChoice.wallpaper)
    }

    @Test fun explicitClockOrWallpaperChoicePreventsLegacyMigration() {
        val clock = LegacyVisualMigration.defaults(0, "doto", false, "dots", "plain")
        assertEquals("doto", clock.font)
        assertFalse(clock.dockLabels)
        assertEquals("dots", clock.clockStyle)
        val wallpaper = LegacyVisualMigration.defaults(1, "system", true, "solid", "custom")
        assertEquals("solid", wallpaper.clockStyle)
        assertEquals("custom", wallpaper.wallpaper)
    }

    @Test fun explicitNewChoicesPreventLegacyMigration() {
        val result = LegacyVisualMigration.defaults(
            1, "system", true, "solid", "plain", "monochrome", false, false
        )
        assertEquals("solid", result.clockStyle)
        assertEquals("plain", result.wallpaper)
        assertEquals("monochrome", result.iconStyle)
        assertFalse(result.homeLabels)
        assertFalse(result.showHomeClock)
    }

    @Test fun freshInstallUsesOs3Defaults() {
        val result = LegacyVisualMigration.defaults(0, null, null, null)
        assertEquals("system", result.font)
        assertTrue(result.dockLabels)
        assertEquals("analog", result.clockStyle)
        assertEquals("stock", result.wallpaper)
        assertEquals("original", result.iconStyle)
        assertTrue(result.homeLabels)
        assertTrue(result.showHomeClock)
    }
}
