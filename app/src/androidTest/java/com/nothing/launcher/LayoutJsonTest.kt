package com.nothing.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nothing.launcher.model.HomePage
import com.nothing.launcher.model.LauncherLayout
import com.nothing.launcher.model.LayoutJson
import com.nothing.launcher.model.Shortcut
import com.nothing.launcher.model.WidgetPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayoutJsonTest {
    @Test fun layoutRoundTripPreservesPagesDockAndWidgets() {
        val original = LauncherLayout(
            initialized = true,
            pages = mutableListOf(HomePage(
                shortcuts = mutableListOf(Shortcut("com.example/.Main", 2)),
                widgets = mutableListOf(WidgetPlacement("widget-1", "battery", span = 2))
            )),
            dock = mutableListOf("com.example/.Main", null, null, null, null)
        )
        val restored = LayoutJson.parse(LayoutJson.toJson(original).toString())
        assertEquals(original, restored)
    }

    @Test fun corruptOrUnsupportedLayoutIsRejected() {
        var rejected = false
        try { LayoutJson.parse("{\"schema\":99,\"pages\":[],\"dock\":[]}") } catch (_: Throwable) { rejected = true }
        assertTrue(rejected)
    }
}
