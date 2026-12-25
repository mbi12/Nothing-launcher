package com.nothing.launcher.model

import android.content.ComponentName
import android.content.Intent
import android.net.Uri

/** A real launcher activity reported by PackageManager. Never a sample app. */
data class AppEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val categories: List<String> = emptyList(),
    val updatedAt: Long = 0L,
    val launchAction: String = Intent.ACTION_MAIN,
    val launchData: String? = null
) {
    val component: ComponentName get() = ComponentName(packageName, className)
    val id: String get() = component.flattenToString()

    fun launchIntent(): Intent = Intent(launchAction)
        // Keep the resolved action/data for non-LAUNCHER dock activities (DIAL, SENDTO, VIEW…).
        .setComponent(component)
        .apply { if (launchData != null) data = Uri.parse(launchData) }
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
}

data class Shortcut(val component: String, val slot: Int)

data class WidgetPlacement(
    val id: String,
    val type: String,
    val span: Int = 1,
    val appWidgetId: Int? = null,
    val provider: String? = null
)

data class HomePage(
    val shortcuts: MutableList<Shortcut> = mutableListOf(),
    val widgets: MutableList<WidgetPlacement> = mutableListOf()
)

data class LauncherLayout(
    val version: Int = LayoutJson.CURRENT_VERSION,
    var initialized: Boolean = false,
    var pages: MutableList<HomePage> = mutableListOf(HomePage()),
    var dock: MutableList<String?> = MutableList(5) { null }
) {
    fun deepCopy(): LauncherLayout = LauncherLayout(
        version = version,
        initialized = initialized,
        pages = pages.map { page ->
            HomePage(
                page.shortcuts.map { it.copy() }.toMutableList(),
                page.widgets.map { it.copy() }.toMutableList()
            )
        }.toMutableList(),
        dock = dock.toMutableList()
    )
}

enum class WidgetType(val id: String) {
    CLOCK("clock"),
    CALENDAR("calendar"),
    WEATHER("weather"),
    BATTERY("battery"),
    MUSIC("music"),
    SCREEN_TIME("screen_time"),
    SYSTEM("system");

    companion object {
        fun from(id: String): WidgetType? = values().firstOrNull { it.id == id }
    }
}
