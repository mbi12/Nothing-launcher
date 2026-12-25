package com.nothing.launcher.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Versioned, strict JSON persistence. Invalid data is rejected rather than partially applied. */
object LayoutJson {
    const val CURRENT_VERSION = 1

    fun toJson(layout: LauncherLayout): JSONObject {
        val root = JSONObject()
            .put("schema", CURRENT_VERSION)
            .put("initialized", layout.initialized)
        val pages = JSONArray()
        layout.pages.forEach { page ->
            val pageJson = JSONObject()
            val shortcuts = JSONArray()
            page.shortcuts.forEach { shortcut ->
                shortcuts.put(JSONObject()
                    .put("component", shortcut.component)
                    .put("slot", shortcut.slot))
            }
            val widgets = JSONArray()
            page.widgets.forEach { widget ->
                widgets.put(JSONObject()
                    .put("id", widget.id)
                    .put("type", widget.type)
                    .put("span", widget.span)
                    .put("appWidgetId", widget.appWidgetId ?: JSONObject.NULL)
                    .put("provider", widget.provider ?: JSONObject.NULL))
            }
            pageJson.put("shortcuts", shortcuts).put("widgets", widgets)
            pages.put(pageJson)
        }
        val dock = JSONArray()
        layout.dock.forEach { dock.put(it ?: JSONObject.NULL) }
        return root.put("pages", pages).put("dock", dock)
    }

    fun fromJson(root: JSONObject): LauncherLayout {
        val schema = root.getInt("schema")
        require(schema in 1..CURRENT_VERSION) { "Unsupported layout schema: $schema" }
        val pages = mutableListOf<HomePage>()
        val pagesJson = root.getJSONArray("pages")
        require(pagesJson.length() in 1..12) { "Invalid page count" }
        for (i in 0 until pagesJson.length()) {
            val pageJson = pagesJson.getJSONObject(i)
            val shortcuts = mutableListOf<Shortcut>()
            val shortcutJson = pageJson.optJSONArray("shortcuts") ?: JSONArray()
            for (j in 0 until shortcutJson.length()) {
                val item = shortcutJson.getJSONObject(j)
                val component = item.getString("component")
                val slot = item.getInt("slot")
                require(component.isNotBlank() && slot >= 0 && slot < 36) { "Invalid shortcut" }
                shortcuts.add(Shortcut(component, slot))
            }
            val widgets = mutableListOf<WidgetPlacement>()
            val widgetJson = pageJson.optJSONArray("widgets") ?: JSONArray()
            for (j in 0 until widgetJson.length()) {
                val item = widgetJson.getJSONObject(j)
                val type = item.getString("type")
                require(WidgetType.from(type) != null) { "Invalid widget type" }
                widgets.add(WidgetPlacement(
                    id = item.getString("id"),
                    type = type,
                    span = item.optInt("span", 1).coerceIn(1, 2),
                    appWidgetId = if (item.isNull("appWidgetId")) null else item.getInt("appWidgetId"),
                    provider = if (item.isNull("provider")) null else item.getString("provider")
                ))
            }
            pages.add(HomePage(shortcuts, widgets))
        }
        val dock = mutableListOf<String?>()
        val dockJson = root.getJSONArray("dock")
        require(dockJson.length() in 4..5) { "Invalid dock size" }
        for (i in 0 until dockJson.length()) {
            dock.add(if (dockJson.isNull(i)) null else dockJson.getString(i))
        }
        return LauncherLayout(
            version = CURRENT_VERSION,
            initialized = root.optBoolean("initialized", false),
            pages = pages,
            dock = dock
        )
    }

    @Throws(JSONException::class)
    fun parse(text: String): LauncherLayout = fromJson(JSONObject(text))
}
