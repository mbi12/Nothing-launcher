package com.nothing.launcher

import com.nothing.launcher.icon.Glyph
import com.nothing.launcher.icon.GlyphLibrary
import com.nothing.launcher.model.AppEntry
import com.nothing.launcher.util.AppSearch
import com.nothing.launcher.util.GridMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherLogicTest {
    private fun app(packageName: String, label: String, className: String = "MainActivity") =
        AppEntry(packageName, className, label)

    @Test fun searchIsInstantLiteralAndCaseInsensitive() {
        val apps = listOf(app("com.example.camera", "Camera"), app("com.example.mail", "Email"))
        assertEquals(listOf("Camera"), AppSearch.filter(apps, "CAM", emptySet()).map { it.label })
        assertEquals(listOf("Email"), AppSearch.filter(apps, "example.mail", emptySet()).map { it.label })
        assertTrue(AppSearch.filter(apps, "[", emptySet()).isEmpty())
        assertTrue(AppSearch.filter(apps, ".*", emptySet()).isEmpty())
    }

    @Test fun hiddenPackagesAreExcludedFromEveryQuery() {
        val apps = listOf(app("com.example.camera", "Camera"), app("com.example.mail", "Email"))
        val result = AppSearch.filter(apps, "", setOf("com.example.camera"))
        assertEquals(listOf("Email"), result.map { it.label })
        assertFalse(result.any { it.packageName == "com.example.camera" })
    }

    @Test fun commonAppsHaveHandDesignedGlyphsAndUnknownAppsFallBack() {
        assertEquals(Glyph.CAMERA, GlyphLibrary.forApp(app("com.android.camera", "Camera")))
        assertEquals(Glyph.PHONE, GlyphLibrary.forApp(app("com.google.android.dialer", "Phone")))
        assertEquals(Glyph.BROWSER, GlyphLibrary.forApp(app("org.mozilla.firefox", "Firefox")))
        assertEquals(Glyph.OTHER, GlyphLibrary.forApp(app("com.unknown.app", "Unknown")))
        Glyph.values().forEach { glyph ->
            assertEquals(7, glyph.rows.size)
            assertTrue(glyph.rows.all { it.length == 7 })
        }
    }

    @Test fun gridCapacityIsBoundedAndSlotsAreContiguous() {
        assertEquals(16, GridMath.capacity(4, 4))
        assertEquals(9, GridMath.capacity(1, 1))
        assertEquals(36, GridMath.capacity(99, 99))
        assertEquals(8, GridMath.defaultHomeShortcutCount(4))
        assertEquals(10, GridMath.defaultHomeShortcutCount(5))
        assertEquals(listOf(0, 1, 2), GridMath.normalizedSlots(listOf(8, 2, 2, 5), 4, 4))
    }
}
