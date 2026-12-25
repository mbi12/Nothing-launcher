package com.nothing.launcher.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Versioned, strict JSON persistence. Invalid data is rejected rather than partially applied. */
object LayoutJson {
    const val CURRENT_VERSION = 1
    const val MAX_PAGES = 12
    const val MAX_SLOTS = 36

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
        require(root.getInt("schema") == CURRENT_VERSION) { "Unsupported layout schema" }
        val initialized = root.getBoolean("initialized")
        val pagesJson = root.getJSONArray("pages")
        require(pagesJson.length() in 1..MAX_PAGES) { "Invalid page count" }
        val pages = mutableListOf<HomePage>()
        val widgetIds = mutableSetOf<String>()
        val widgetIdsOnHost = mutableSetOf<Int>()
        for (i in 0 until pagesJson.length()) {
            val pageJson = pagesJson.getJSONObject(i)
            val shortcuts = mutableListOf<Shortcut>()
            val shortcutJson = pageJson.getJSONArray("shortcuts")
            val slots = mutableSetOf<Int>()
            for (j in 0 until shortcutJson.length()) {
                val item = shortcutJson.getJSONObject(j)
                val component = item.getString("component")
                val slot = item.getInt("slot")
                require(isValidComponent(component)) { "Invalid shortcut component" }
                require(slot in 0 until MAX_SLOTS) { "Invalid shortcut slot" }
                require(slots.add(slot)) { "Duplicate shortcut slot" }
                shortcuts.add(Shortcut(component, slot))
            }
            val widgets = mutableListOf<WidgetPlacement>()
            val widgetJson = pageJson.getJSONArray("widgets")
            for (j in 0 until widgetJson.length()) {
                val item = widgetJson.getJSONObject(j)
                val id = item.getString("id")
                val type = item.getString("type")
                val widgetType = WidgetType.from(type)
                val span = item.getInt("span")
                require(id.isNotBlank() && widgetIds.add(id)) { "Invalid or duplicate widget ID" }
                require(widgetType != null) { "Invalid widget type" }
                require(span == 1 || span == 2) { "Invalid widget span" }
                val appWidgetId = if (item.isNull("appWidgetId")) null else item.getInt("appWidgetId")
                val provider = if (item.isNull("provider")) null else item.getString("provider")
                if (widgetType == WidgetType.SYSTEM) {
                    require(appWidgetId != null && appWidgetId > 0) { "Invalid system widget ID" }
                    require(provider != null && isValidComponent(provider)) { "Invalid system widget provider" }
                    require(widgetIdsOnHost.add(appWidgetId)) { "Duplicate system widget ID" }
                } else {
                    require(appWidgetId == null && provider == null) { "Custom widget has system fields" }
                }
                widgets.add(WidgetPlacement(id, type, span, appWidgetId, provider))
            }
            pages.add(HomePage(shortcuts, widgets))
        }
        val dock = mutableListOf<String?>()
        val dockJson = root.getJSONArray("dock")
        require(dockJson.length() in 4..5) { "Invalid dock size" }
        for (i in 0 until dockJson.length()) {
            val component = if (dockJson.isNull(i)) null else dockJson.getString(i)
            require(component == null || isValidComponent(component)) { "Invalid dock component" }
            dock.add(component)
        }
        return LauncherLayout(
            version = CURRENT_VERSION,
            initialized = initialized,
            pages = pages,
            dock = dock
        )
    }

    /** ComponentName's flattened form is package/class; reject ambiguous or blank values. */
    fun isValidComponent(component: String): Boolean {
        if (component.isBlank() || component.any { it.isWhitespace() }) return false
        val slash = component.indexOf('/')
        return slash > 0 && slash < component.lastIndex && component.indexOf('/', slash + 1) == -1
    }

    @Throws(JSONException::class)
    fun parse(text: String): LauncherLayout {
        require(text.isNotBlank()) { "Blank layout" }
        return fromJson(JSONObject(text))
    }
}
