package com.nothing.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "launcher_settings")

class SettingsStore(private val context: Context) {
    val settings: Flow<LauncherSettings> = context.settingsDataStore.data.map { p ->
        LauncherSettings(
            iconSizeDp = p[Keys.ICON_SIZE] ?: 56,
            homeColumns = p[Keys.HOME_COLUMNS] ?: 4,
            homeRows = p[Keys.HOME_ROWS] ?: 4,
            drawerColumns = p[Keys.DRAWER_COLUMNS] ?: 4,
            dockCount = (p[Keys.DOCK_COUNT] ?: 5).coerceIn(4, 5),
            dockLabels = p[Keys.DOCK_LABELS] ?: false,
            clock24Hour = p[Keys.CLOCK_24] ?: true,
            dateFormat = p[Keys.DATE_FORMAT] ?: "EEE, d MMM",
            font = p[Keys.FONT] ?: "doto",
            darkTheme = p[Keys.DARK_THEME] ?: true,
            wallpaper = p[Keys.WALLPAPER] ?: "plain",
            wallpaperUri = p[Keys.WALLPAPER_URI],
            drawerSort = p[Keys.DRAWER_SORT] ?: true,
            animationSpeed = (p[Keys.ANIMATION_SPEED] ?: 1).coerceIn(0, 2),
            swipeUp = p[Keys.SWIPE_UP] ?: true,
            swipeDown = p[Keys.SWIPE_DOWN] ?: false,
            doubleTapLock = p[Keys.DOUBLE_TAP_LOCK] ?: false,
            doubleTapApp = p[Keys.DOUBLE_TAP_APP] ?: false,
            doubleTapComponent = p[Keys.DOUBLE_TAP_COMPONENT],
            pinchEdit = p[Keys.PINCH_EDIT] ?: true,
            hiddenPackages = p[Keys.HIDDEN] ?: emptySet(),
            iconPack = p[Keys.ICON_PACK] ?: "",
            showWeather = p[Keys.SHOW_WEATHER] ?: false,
            onboardingComplete = p[Keys.ONBOARDING] ?: false
        )
    }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.settingsDataStore.edit { prefs ->
            val old = LauncherSettings(
                iconSizeDp = prefs[Keys.ICON_SIZE] ?: 56,
                homeColumns = prefs[Keys.HOME_COLUMNS] ?: 4,
                homeRows = prefs[Keys.HOME_ROWS] ?: 4,
                drawerColumns = prefs[Keys.DRAWER_COLUMNS] ?: 4,
                dockCount = prefs[Keys.DOCK_COUNT] ?: 5,
                dockLabels = prefs[Keys.DOCK_LABELS] ?: false,
                clock24Hour = prefs[Keys.CLOCK_24] ?: true,
                dateFormat = prefs[Keys.DATE_FORMAT] ?: "EEE, d MMM",
                font = prefs[Keys.FONT] ?: "doto",
                darkTheme = prefs[Keys.DARK_THEME] ?: true,
                wallpaper = prefs[Keys.WALLPAPER] ?: "plain",
                wallpaperUri = prefs[Keys.WALLPAPER_URI],
                drawerSort = prefs[Keys.DRAWER_SORT] ?: true,
                animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1,
                swipeUp = prefs[Keys.SWIPE_UP] ?: true,
                swipeDown = prefs[Keys.SWIPE_DOWN] ?: false,
                doubleTapLock = prefs[Keys.DOUBLE_TAP_LOCK] ?: false,
                doubleTapApp = prefs[Keys.DOUBLE_TAP_APP] ?: false,
                doubleTapComponent = prefs[Keys.DOUBLE_TAP_COMPONENT],
                pinchEdit = prefs[Keys.PINCH_EDIT] ?: true,
                hiddenPackages = prefs[Keys.HIDDEN] ?: emptySet(),
                iconPack = prefs[Keys.ICON_PACK] ?: "",
                showWeather = prefs[Keys.SHOW_WEATHER] ?: false,
                onboardingComplete = prefs[Keys.ONBOARDING] ?: false
            )
            val n = transform(old)
            prefs[Keys.ICON_SIZE] = n.iconSizeDp.coerceIn(40, 80)
            prefs[Keys.HOME_COLUMNS] = n.homeColumns.coerceIn(3, 6)
            prefs[Keys.HOME_ROWS] = n.homeRows.coerceIn(3, 6)
            prefs[Keys.DRAWER_COLUMNS] = n.drawerColumns.coerceIn(3, 6)
            prefs[Keys.DOCK_COUNT] = n.dockCount.coerceIn(4, 5)
            prefs[Keys.DOCK_LABELS] = n.dockLabels
            prefs[Keys.CLOCK_24] = n.clock24Hour
            prefs[Keys.DATE_FORMAT] = n.dateFormat
            prefs[Keys.FONT] = n.font
            prefs[Keys.DARK_THEME] = n.darkTheme
            prefs[Keys.WALLPAPER] = n.wallpaper
            if (n.wallpaperUri == null) prefs.remove(Keys.WALLPAPER_URI) else prefs[Keys.WALLPAPER_URI] = n.wallpaperUri
            prefs[Keys.DRAWER_SORT] = n.drawerSort
            prefs[Keys.ANIMATION_SPEED] = n.animationSpeed.coerceIn(0, 2)
            prefs[Keys.SWIPE_UP] = n.swipeUp
            prefs[Keys.SWIPE_DOWN] = n.swipeDown
            prefs[Keys.DOUBLE_TAP_LOCK] = n.doubleTapLock
            prefs[Keys.DOUBLE_TAP_APP] = n.doubleTapApp
            if (n.doubleTapComponent == null) prefs.remove(Keys.DOUBLE_TAP_COMPONENT) else prefs[Keys.DOUBLE_TAP_COMPONENT] = n.doubleTapComponent
            prefs[Keys.PINCH_EDIT] = n.pinchEdit
            prefs[Keys.HIDDEN] = n.hiddenPackages
            prefs[Keys.ICON_PACK] = n.iconPack
            prefs[Keys.SHOW_WEATHER] = n.showWeather
            prefs[Keys.ONBOARDING] = n.onboardingComplete
            // Synchronous first-run routing cache; DataStore remains the source of truth.
            context.getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
                .edit().putBoolean("onboarding_complete", n.onboardingComplete).apply()
        }
    }

    companion object {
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
        }
    }
}
