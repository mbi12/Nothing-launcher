package com.nothing.launcher.data

import android.content.Context
import android.net.Uri
import com.nothing.launcher.model.LayoutJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** SAF-based, schema-validated backup containing both settings and home layout. */
object BackupManager {
    private const val SCHEMA = 1

    suspend fun export(context: Context, uri: Uri, settingsStore: SettingsStore, layoutStore: LayoutStore): Boolean {
        val settings = settingsStore.settings.first()
        val root = JSONObject()
            .put("schema", SCHEMA)
            .put("settings", settingsToJson(settings))
            .put("layout", LayoutJson.toJson(layoutStore.value))
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
                stream.bufferedWriter().use { it.write(root.toString()) }
                true
            } catch (_: Throwable) { false }
        }
    }

    suspend fun restore(context: Context, uri: Uri, settingsStore: SettingsStore, layoutStore: LayoutStore): Boolean {
        val text = withContext(Dispatchers.IO) {
            try { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (_: Throwable) { null }
        } ?: return false
        return try {
            val root = JSONObject(text)
            require(root.getInt("schema") == SCHEMA)
            val restoredSettings = settingsFromJson(root.getJSONObject("settings"))
            val restoredLayout = LayoutJson.fromJson(root.getJSONObject("layout"))
            settingsStore.update { restoredSettings }
            layoutStore.replace(restoredLayout)
            true
        } catch (_: Throwable) { false }
    }

    private fun settingsToJson(s: LauncherSettings) = JSONObject()
        .put("iconSizeDp", s.iconSizeDp)
        .put("homeColumns", s.homeColumns)
        .put("homeRows", s.homeRows)
        .put("drawerColumns", s.drawerColumns)
        .put("dockCount", s.dockCount)
        .put("dockLabels", s.dockLabels)
        .put("clock24Hour", s.clock24Hour)
        .put("dateFormat", s.dateFormat)
        .put("font", s.font)
        .put("darkTheme", s.darkTheme)
        .put("wallpaper", s.wallpaper)
        .put("wallpaperUri", s.wallpaperUri ?: JSONObject.NULL)
        .put("drawerSort", s.drawerSort)
        .put("animationSpeed", s.animationSpeed)
        .put("swipeUp", s.swipeUp)
        .put("swipeDown", s.swipeDown)
        .put("doubleTapLock", s.doubleTapLock)
        .put("doubleTapApp", s.doubleTapApp)
        .put("doubleTapComponent", s.doubleTapComponent ?: JSONObject.NULL)
        .put("pinchEdit", s.pinchEdit)
        .put("hiddenPackages", JSONArray(s.hiddenPackages))
        .put("iconPack", s.iconPack)
        .put("showWeather", s.showWeather)
        .put("onboardingComplete", s.onboardingComplete)

    private fun settingsFromJson(j: JSONObject): LauncherSettings {
        val hidden = mutableSetOf<String>()
        val hiddenJson = j.getJSONArray("hiddenPackages")
        for (i in 0 until hiddenJson.length()) hidden.add(hiddenJson.getString(i))
        val wallpaper = j.getString("wallpaper")
        require(wallpaper in setOf("plain", "dots", "grid", "system", "custom"))
        require(j.getString("font") in setOf("doto", "system"))
        return LauncherSettings(
            iconSizeDp = j.getInt("iconSizeDp").coerceIn(40, 80),
            homeColumns = j.getInt("homeColumns").coerceIn(3, 6),
            homeRows = j.getInt("homeRows").coerceIn(3, 6),
            drawerColumns = j.getInt("drawerColumns").coerceIn(3, 6),
            dockCount = j.getInt("dockCount").coerceIn(4, 5),
            dockLabels = j.getBoolean("dockLabels"),
            clock24Hour = j.getBoolean("clock24Hour"),
            dateFormat = j.getString("dateFormat"),
            font = j.getString("font"),
            darkTheme = j.getBoolean("darkTheme"),
            wallpaper = wallpaper,
            wallpaperUri = if (j.isNull("wallpaperUri")) null else j.getString("wallpaperUri"),
            drawerSort = j.getBoolean("drawerSort"),
            animationSpeed = j.getInt("animationSpeed").coerceIn(0, 2),
            swipeUp = j.getBoolean("swipeUp"),
            swipeDown = j.getBoolean("swipeDown"),
            doubleTapLock = j.getBoolean("doubleTapLock"),
            doubleTapApp = j.getBoolean("doubleTapApp"),
            doubleTapComponent = if (j.isNull("doubleTapComponent")) null else j.getString("doubleTapComponent"),
            pinchEdit = j.getBoolean("pinchEdit"),
            hiddenPackages = hidden,
            iconPack = j.getString("iconPack"),
            showWeather = j.getBoolean("showWeather"),
            onboardingComplete = j.getBoolean("onboardingComplete")
        )
    }
}
