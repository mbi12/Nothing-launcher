package com.nothing.launcher.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "launcher_settings")

class SettingsStore(private val context: Context) {
    val settings: Flow<LauncherSettings> = context.settingsDataStore.data
        .catch { error ->
            Log.e(TAG, "Settings could not be read; using defaults", error)
            emit(emptyPreferences())
        }
        .map { preferences -> read(preferences) }

    /** DataStore's edit is atomic; false means the caller must not claim a successful save. */
    suspend fun update(transform: (LauncherSettings) -> LauncherSettings): Boolean = try {
        context.settingsDataStore.edit { preferences ->
            val old = read(preferences)
            val updated = transform(old).sanitized()
            write(preferences, updated)
            // Synchronous first-run routing cache; DataStore remains the source of truth.
            val cached = context.getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
                .edit().putBoolean("onboarding_complete", updated.onboardingComplete).commit()
            if (!cached) throw IllegalStateException("Could not update onboarding state")
        }
        true
    } catch (error: Throwable) {
        Log.e(TAG, "Could not persist settings", error)
        false
    }

    private fun read(p: Preferences): LauncherSettings {
        val visual = LegacyVisualMigration.defaults(
            storedVersion = p[Keys.VISUAL_DEFAULTS_VERSION] ?: 0,
            storedFont = p[Keys.FONT],
            storedDockLabels = p[Keys.DOCK_LABELS],
            storedClockStyle = p[Keys.CLOCK_STYLE],
            storedWallpaper = p[Keys.WALLPAPER],
            storedIconStyle = p[Keys.ICON_STYLE],
            storedHomeLabels = p[Keys.HOME_LABELS],
            storedShowHomeClock = p[Keys.SHOW_HOME_CLOCK]
        )
        return LauncherSettings(
            iconSizeDp = p[Keys.ICON_SIZE] ?: 56,
            homeColumns = p[Keys.HOME_COLUMNS] ?: 4,
            homeRows = p[Keys.HOME_ROWS] ?: 4,
            drawerColumns = p[Keys.DRAWER_COLUMNS] ?: 4,
            dockCount = p[Keys.DOCK_COUNT] ?: 4,
            dockLabels = visual.dockLabels,
            clock24Hour = p[Keys.CLOCK_24] ?: true,
            dateFormat = p[Keys.DATE_FORMAT] ?: "EEE, d MMM",
            font = visual.font,
            darkTheme = p[Keys.DARK_THEME] ?: true,
            wallpaper = visual.wallpaper,
            wallpaperUri = p[Keys.WALLPAPER_URI],
            drawerSort = p[Keys.DRAWER_SORT] ?: true,
            animationSpeed = p[Keys.ANIMATION_SPEED] ?: 1,
            swipeUp = p[Keys.SWIPE_UP] ?: true,
            swipeDown = p[Keys.SWIPE_DOWN] ?: false,
            doubleTapLock = p[Keys.DOUBLE_TAP_LOCK] ?: false,
            doubleTapApp = p[Keys.DOUBLE_TAP_APP] ?: false,
            doubleTapComponent = p[Keys.DOUBLE_TAP_COMPONENT],
            pinchEdit = p[Keys.PINCH_EDIT] ?: true,
            hiddenPackages = p[Keys.HIDDEN] ?: emptySet(),
            iconPack = p[Keys.ICON_PACK] ?: "",
            showWeather = p[Keys.SHOW_WEATHER] ?: false,
            onboardingComplete = p[Keys.ONBOARDING] ?: false,
            clockStyle = visual.clockStyle,
            iconStyle = visual.iconStyle,
            homeLabels = visual.homeLabels,
            showHomeClock = visual.showHomeClock
        ).sanitized()
    }

    private fun write(p: MutablePreferences, n: LauncherSettings) {
        p[Keys.ICON_SIZE] = n.iconSizeDp
        p[Keys.HOME_COLUMNS] = n.homeColumns
        p[Keys.HOME_ROWS] = n.homeRows
        p[Keys.DRAWER_COLUMNS] = n.drawerColumns
        p[Keys.DOCK_COUNT] = n.dockCount
        p[Keys.DOCK_LABELS] = n.dockLabels
        p[Keys.CLOCK_24] = n.clock24Hour
        p[Keys.DATE_FORMAT] = n.dateFormat
        p[Keys.FONT] = n.font
        p[Keys.DARK_THEME] = n.darkTheme
        p[Keys.WALLPAPER] = n.wallpaper
        if (n.wallpaperUri == null) p.remove(Keys.WALLPAPER_URI) else p[Keys.WALLPAPER_URI] = n.wallpaperUri
        p[Keys.DRAWER_SORT] = n.drawerSort
        p[Keys.ANIMATION_SPEED] = n.animationSpeed
        p[Keys.SWIPE_UP] = n.swipeUp
        p[Keys.SWIPE_DOWN] = n.swipeDown
        p[Keys.DOUBLE_TAP_LOCK] = n.doubleTapLock
        p[Keys.DOUBLE_TAP_APP] = n.doubleTapApp
        if (n.doubleTapComponent == null) p.remove(Keys.DOUBLE_TAP_COMPONENT) else p[Keys.DOUBLE_TAP_COMPONENT] = n.doubleTapComponent
        p[Keys.PINCH_EDIT] = n.pinchEdit
        p[Keys.HIDDEN] = n.hiddenPackages
        p[Keys.ICON_PACK] = n.iconPack
        p[Keys.SHOW_WEATHER] = n.showWeather
        p[Keys.ONBOARDING] = n.onboardingComplete
        p[Keys.CLOCK_STYLE] = n.clockStyle
        p[Keys.ICON_STYLE] = n.iconStyle
        p[Keys.HOME_LABELS] = n.homeLabels
        p[Keys.SHOW_HOME_CLOCK] = n.showHomeClock
        p[Keys.VISUAL_DEFAULTS_VERSION] = LegacyVisualMigration.VERSION
    }

    companion object {
        private const val TAG = "SettingsStore"

        private object Keys {
            val ICON_SIZE = intPreferencesKey("icon_size")
            val HOME_COLUMNS = intPreferencesKey("home_columns")
            val HOME_ROWS = intPreferencesKey("home_rows")
            val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
            val DOCK_COUNT = intPreferencesKey("dock_count")
            val DOCK_LABELS = booleanPreferencesKey("dock_labels")
            val CLOCK_24 = booleanPreferencesKey("clock_24")
            val DATE_FORMAT = stringPreferencesKey("date_format")
            val FONT = stringPreferencesKey("font")
            val DARK_THEME = booleanPreferencesKey("dark_theme")
            val WALLPAPER = stringPreferencesKey("wallpaper")
            val WALLPAPER_URI = stringPreferencesKey("wallpaper_uri")
            val DRAWER_SORT = booleanPreferencesKey("drawer_sort")
            val ANIMATION_SPEED = intPreferencesKey("animation_speed")
            val SWIPE_UP = booleanPreferencesKey("swipe_up")
            val SWIPE_DOWN = booleanPreferencesKey("swipe_down")
            val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
            val DOUBLE_TAP_APP = booleanPreferencesKey("double_tap_app")
            val DOUBLE_TAP_COMPONENT = stringPreferencesKey("double_tap_component")
            val PINCH_EDIT = booleanPreferencesKey("pinch_edit")
            val HIDDEN = stringSetPreferencesKey("hidden_packages")
            val ICON_PACK = stringPreferencesKey("icon_pack")
            val SHOW_WEATHER = booleanPreferencesKey("show_weather")
            val ONBOARDING = booleanPreferencesKey("onboarding_complete")
            val CLOCK_STYLE = stringPreferencesKey("clock_style")
            val ICON_STYLE = stringPreferencesKey("icon_style")
            val HOME_LABELS = booleanPreferencesKey("home_labels")
            val SHOW_HOME_CLOCK = booleanPreferencesKey("show_home_clock")
            val VISUAL_DEFAULTS_VERSION = intPreferencesKey("visual_defaults_version")
        }
    }
}
