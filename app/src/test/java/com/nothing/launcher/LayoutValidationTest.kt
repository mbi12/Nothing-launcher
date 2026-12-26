package com.nothing.launcher

import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.model.HomePage
import com.nothing.launcher.model.LauncherLayout
import com.nothing.launcher.model.LayoutJson
import com.nothing.launcher.model.Shortcut
import com.nothing.launcher.model.WidgetPlacement
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutValidationTest {
    private fun validLayout() = LauncherLayout(
        initialized = true,
        pages = mutableListOf(HomePage(
            shortcuts = mutableListOf(Shortcut("com.example/.Main", 2)),
            widgets = mutableListOf(WidgetPlacement("widget-1", "battery", span = 2))
        )),
        dock = mutableListOf("com.example/.Main", null, null, null, null)
    )

    @Test fun validLayoutRoundTripsWithoutLosingWidgetOrDockData() {
        val original = validLayout()
        assertEquals(original, LayoutJson.parse(LayoutJson.toJson(original).toString()))
    }

    @Test fun duplicateSlotsAndInvalidComponentsAreRejected() {
        val duplicate = LayoutJson.toJson(validLayout())
        duplicate.getJSONArray("pages").getJSONObject(0).getJSONArray("shortcuts")
            .put(JSONObject().put("component", "com.example/.Other").put("slot", 2))
        assertTrue(runCatching { LayoutJson.fromJson(duplicate) }.isFailure)
        val malformed = LayoutJson.toJson(validLayout())
        malformed.getJSONArray("pages").getJSONObject(0).getJSONArray("shortcuts")
            .getJSONObject(0).put("component", "not-a-component")
        assertTrue(runCatching { LayoutJson.fromJson(malformed) }.isFailure)
    }

    @Test fun widgetSpanAndSystemFieldsAreNotSilentlyRepaired() {
        val invalidSpan = LayoutJson.toJson(validLayout())
        invalidSpan.getJSONArray("pages").getJSONObject(0).getJSONArray("widgets")
            .getJSONObject(0).put("span", 99)
        assertTrue(runCatching { LayoutJson.fromJson(invalidSpan) }.isFailure)
        val missingProvider = LayoutJson.toJson(validLayout())
        val widget = missingProvider.getJSONArray("pages").getJSONObject(0).getJSONArray("widgets").getJSONObject(0)
        widget.put("type", "system").put("appWidgetId", 42).put("provider", JSONObject.NULL)
        assertTrue(runCatching { LayoutJson.fromJson(missingProvider) }.isFailure)
    }

    @Test fun componentValidatorRejectsAmbiguousValues() {
        assertTrue(LayoutJson.isValidComponent("com.example/.Main"))
        assertTrue(LayoutJson.isValidComponent("com.example/com.example.Main"))
        assertFalse(LayoutJson.isValidComponent("com.example"))
        assertFalse(LayoutJson.isValidComponent("/Main"))
        assertFalse(LayoutJson.isValidComponent("com.example/"))
        assertFalse(LayoutJson.isValidComponent("com.example /Main"))
    }

    @Test fun os3VisualDefaultsAreStable() {
        val settings = LauncherSettings()
        assertEquals("system", settings.font)
        assertEquals("analog", settings.clockStyle)
        assertEquals("stock", settings.wallpaper)
        assertEquals("original", settings.iconStyle)
        assertEquals(4, settings.dockCount)
        assertTrue(settings.dockLabels)
        assertTrue(settings.homeLabels)
        assertTrue(settings.showHomeClock)
    }

    @Test fun settingsSnapshotIsBoundedAndUsesKnownValues() {
        val settings = LauncherSettings(
            iconSizeDp = 999,
            homeColumns = 0,
            homeRows = 99,
            drawerColumns = 1,
            dockCount = 20,
            animationSpeed = -4,
            font = "unknown",
            clockStyle = "unknown",
            iconStyle = "unknown",
            wallpaper = "unknown",
            dateFormat = "",
            hiddenPackages = setOf("", "com.example")
        ).sanitized()
        assertEquals(80, settings.iconSizeDp)
        assertEquals(4, settings.homeColumns)
        assertEquals(6, settings.homeRows)
        assertEquals(4, settings.drawerColumns)
        assertEquals(5, settings.dockCount)
        assertEquals(0, settings.animationSpeed)
        assertEquals("system", settings.font)
        assertEquals("analog", settings.clockStyle)
        assertEquals("original", settings.iconStyle)
        assertEquals("stock", settings.wallpaper)
        assertEquals("EEE, d MMM", settings.dateFormat)
        assertEquals(setOf("com.example"), settings.hiddenPackages)
    }
}
