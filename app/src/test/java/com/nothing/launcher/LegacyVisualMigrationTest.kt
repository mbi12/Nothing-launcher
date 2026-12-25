package com.nothing.launcher

import com.nothing.launcher.data.LegacyVisualMigration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyVisualMigrationTest {
    @Test fun exactLegacyDefaultsMoveToReadableVisuals() {
        val result = LegacyVisualMigration.defaults(0, "doto", false, null)
        assertEquals("system", result.font)
        assertTrue(result.dockLabels)
        assertEquals("solid", result.clockStyle)
    }

    @Test fun savedVersionPreservesLaterChoices() {
        val result = LegacyVisualMigration.defaults(
            LegacyVisualMigration.VERSION, "doto", false, "dots"
        )
        assertEquals("doto", result.font)
        assertFalse(result.dockLabels)
        assertEquals("dots", result.clockStyle)
    }

    @Test fun partialLegacyValuesAreNotOverwritten() {
        val dotoChoice = LegacyVisualMigration.defaults(0, "doto", true, null)
        assertEquals("doto", dotoChoice.font)
        assertTrue(dotoChoice.dockLabels)
        val hiddenLabelChoice = LegacyVisualMigration.defaults(0, "system", false, null)
        assertEquals("system", hiddenLabelChoice.font)
        assertFalse(hiddenLabelChoice.dockLabels)
    }

    @Test fun explicitClockChoicePreventsLegacyMigration() {
        val result = LegacyVisualMigration.defaults(0, "doto", false, "dots")
        assertEquals("doto", result.font)
        assertFalse(result.dockLabels)
        assertEquals("dots", result.clockStyle)
    }

    @Test fun freshInstallUsesReadableDefaults() {
        val result = LegacyVisualMigration.defaults(0, null, null, null)
        assertEquals("system", result.font)
        assertTrue(result.dockLabels)
        assertEquals("solid", result.clockStyle)
    }
}
