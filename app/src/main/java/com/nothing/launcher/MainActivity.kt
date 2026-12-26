package com.nothing.launcher

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.nothing.launcher.data.AppDiscoveryManager
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.drawer.AppDrawerFragment
import com.nothing.launcher.gesture.GestureManager
import com.nothing.launcher.home.HomeScreenManager
import com.nothing.launcher.model.AppEntry
import com.nothing.launcher.model.WidgetPlacement
import com.nothing.launcher.model.WidgetType
import com.nothing.launcher.ui.AnimationController
import com.nothing.launcher.ui.AppPicker
import com.nothing.launcher.ui.DotMatrixClockView
import com.nothing.launcher.ui.LauncherAccessibilityService
import com.nothing.launcher.ui.LauncherApplication
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.util.AppLauncher
import com.nothing.launcher.util.DefaultLauncherHelper
import com.nothing.launcher.widget.SystemWidgetController
import com.nothing.launcher.widget.WeatherRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Single launcher activity: HOME intent, home pages, dock, drawer and system integration. */
class MainActivity : AppCompatActivity(), AppDrawerFragment.Host {
    private val startupStartedAt = SystemClock.uptimeMillis()
    private lateinit var app: LauncherApplication
    private lateinit var discovery: AppDiscoveryManager
    private lateinit var home: HomeScreenManager
    private lateinit var animation: AnimationController
    private lateinit var gestures: GestureManager
    private lateinit var systemWidgets: SystemWidgetController
    private lateinit var pager: ViewPager2
    private lateinit var drawerContainer: View
    private var currentSettings = LauncherSettings()
    private var apps: List<AppEntry> = emptyList()
    private var discoveryReady = false
    private var drawerOpen = false
    private var drawerFragment: AppDrawerFragment? = null
    private var editing = false
    private var defaultPromptShown = false
    private var loadedPack: String? = null
    private var weatherState: WeatherRepository.State = WeatherRepository.State()
    private var weatherEnabledLast = false
    private var lastDiscoveryErrorAt = 0L

    private var pendingWidgetPage = 0
    private var pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetProvider: ComponentName? = null

    private val widgetPick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val allocatedId = pendingWidgetId
        if (result.resultCode != Activity.RESULT_OK) {
            cancelPendingWidget()
            return@registerForActivityResult
        }
        val data = result.data
        val returnedId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val id = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else allocatedId
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            cancelPendingWidget()
            Toast.makeText(this, "Widget picker did not return an ID", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        if (allocatedId != AppWidgetManager.INVALID_APPWIDGET_ID && allocatedId != id) systemWidgets.delete(allocatedId)
        pendingWidgetId = id
        pendingWidgetProvider = parcelableProvider(data) ?: systemWidgets.info(id)?.provider
        val provider = pendingWidgetProvider
        if (provider == null) {
            cancelPendingWidget()
            Toast.makeText(this, "Widget provider was not returned", Toast.LENGTH_SHORT).show()
        } else if (bindWidget(id, provider)) {
            configureOrAddWidget()
        } else {
            requestWidgetBind(id, provider)
        }
    }

    private val widgetBind = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = pendingWidgetId
        val provider = pendingWidgetProvider
        if (result.resultCode == Activity.RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID && provider != null && bindWidget(id, provider)) {
            configureOrAddWidget()
        } else {
            cancelPendingWidget()
            Toast.makeText(this, "Widget binding was not allowed", Toast.LENGTH_SHORT).show()
        }
    }

    private val widgetConfigure = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) addPendingWidget()
        else {
            cancelPendingWidget()
            Toast.makeText(this, "Widget configuration was cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        app.weatherRepository.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as LauncherApplication
        val onboardingComplete = getSharedPreferences("launcher_state", MODE_PRIVATE)
            .getBoolean("onboarding_complete", false)
        if (!onboardingComplete && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        pager = findViewById(R.id.homePager)
        drawerContainer = findViewById(R.id.drawerContainer)
        animation = AnimationController(this)
        systemWidgets = SystemWidgetController(this)
        setupInsets()
        setupClock()

        discovery = AppDiscoveryManager(
            context = this,
            onChanged = { updated -> onAppsChanged(updated) },
            onError = { onDiscoveryError() }
        )
        home = HomeScreenManager(
            activity = this,
            pager = pager,
            indicator = findViewById(R.id.pageIndicator),
            dock = findViewById(R.id.dockRecycler),
            trashZone = findViewById(R.id.trashZone),
            layoutStore = app.layoutStore,
            discovery = discovery,
            iconEngine = app.iconEngine,
            weather = app.weatherRepository,
            animation = animation,
            actions = HomeScreenManager.HomeActions(
                launch = { launchApp(it) },
                pickApp = { title, callback -> AppPicker.show(this, apps, title, callback) },
                pickWidget = { page -> showWidgetPicker(page) },
                widgetOptions = { page, placement -> showWidgetOptions(page, placement) },
                systemWidgetView = { placement -> systemWidgets.view(placement) },
                removeSystemWidget = { id -> systemWidgets.delete(id) },
                editModeChanged = { value -> onEditModeChanged(value) },
                widgetAction = { action -> handleWidgetAction(action) },
                message = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
            )
        )
        gestures = GestureManager(this, object : GestureManager.Callbacks {
            override fun onSwipeUp() {
                if (currentSettings.swipeUp && !drawerOpen && !editing) openDrawer()
            }
            override fun onSwipeDown() {
                if (!currentSettings.swipeDown) return
                if (drawerOpen) closeDrawer()
                else if (!LauncherAccessibilityService.notifications(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, R.string.notifications_unavailable, Toast.LENGTH_LONG).show()
                }
            }
            override fun onDoubleTap() {
                if (drawerOpen || editing) return
                when {
                    currentSettings.doubleTapLock -> {
                        if (!LauncherAccessibilityService.lock(this@MainActivity)) {
                            Toast.makeText(this@MainActivity, R.string.lock_unavailable, Toast.LENGTH_LONG).show()
                        }
                    }
                    currentSettings.doubleTapApp -> {
                        val component = currentSettings.doubleTapComponent
                        val selected = component?.let(discovery::find)
                        if (selected != null) launchApp(selected)
                        else AppPicker.show(this@MainActivity, apps, "Double-tap app") {
                            lifecycleScope.launch {
                                if (!app.settingsStore.update { s -> s.copy(doubleTapApp = true, doubleTapComponent = it.id) }) {
                                    Toast.makeText(this@MainActivity, "Gesture app could not be saved", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }
            override fun onPinch() {
                if (currentSettings.pinchEdit && !drawerOpen) home.setEditing(true)
            }
            override fun isDoubleTapArea(event: android.view.MotionEvent): Boolean {
                if (drawerOpen || editing) return false
                val root = findViewById<View>(R.id.root) ?: return false
                return !hasInteractiveViewAt(root, event.rawX.toInt(), event.rawY.toInt())
            }
        })
        setupButtons()

        lifecycleScope.launch {
            app.settingsStore.settings.collect { value ->
                currentSettings = value
                applySettings()
            }
        }
        lifecycleScope.launch {
            app.weatherRepository.state.collect { value ->
                weatherState = value
                updateWeatherLine()
            }
        }
        if (savedInstanceState != null) {
            pendingWidgetPage = savedInstanceState.getInt(STATE_WIDGET_PAGE, 0)
            pendingWidgetId = savedInstanceState.getInt(STATE_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            pendingWidgetProvider = savedInstanceState.getString(STATE_WIDGET_PROVIDER)?.let(ComponentName::unflattenFromString)
        }
        if (intent.getBooleanExtra(EXTRA_EDIT_MODE, false)) home.setEditing(true)
        reportStartup()
    }

    override fun onStart() {
        super.onStart()
        if (!::discovery.isInitialized) return
        discovery.register()
        systemWidgets.startListening()
    }

    override fun onResume() {
        super.onResume()
        if (!::home.isInitialized) return
        if (discoveryReady) home.submit(apps, currentSettings)
        if (currentSettings.showWeather) app.weatherRepository.refresh()
        drawerFragment?.submit()
        if (!defaultPromptShown && !DefaultLauncherHelper.isDefault(this)) {
            defaultPromptShown = true
            AlertDialog.Builder(this)
                .setTitle("Set Nothing Launcher as home?")
                .setMessage("Android will ask you to choose the default home app. On EMUI, confirm the system prompt or open Settings > Apps > Default apps > Home app.")
                .setNegativeButton("Not now", null)
                .setPositiveButton("Set default") { _, _ -> DefaultLauncherHelper.request(this) }
                .show()
        }
    }

    override fun onStop() {
        if (::discovery.isInitialized) discovery.unregister()
        if (::systemWidgets.isInitialized) systemWidgets.stopListening()
        super.onStop()
    }

    override fun onDestroy() {
        if (::home.isInitialized) home.destroy()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        findViewById<View>(R.id.root)?.requestApplyInsets()
        if (::home.isInitialized && discoveryReady) home.submit(apps, currentSettings)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_WIDGET_PAGE, pendingWidgetPage)
        outState.putInt(STATE_WIDGET_ID, pendingWidgetId)
        outState.putString(STATE_WIDGET_PROVIDER, pendingWidgetProvider?.flattenToString())
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!::home.isInitialized) return
        if (intent.getBooleanExtra(EXTRA_EDIT_MODE, false)) home.setEditing(true)
        else if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            closeDrawer()
            home.setEditing(false)
        }
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        val handled = super.dispatchTouchEvent(event)
        if (::gestures.isInitialized) gestures.onTouch(event, true)
        return handled
    }

    override fun onBackPressed() {
        when {
            drawerOpen -> closeDrawer()
            editing -> home.setEditing(false)
            else -> super.onBackPressed()
        }
    }

    private fun reportStartup() {
        val root = findViewById<View>(R.id.root) ?: return
        root.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                root.viewTreeObserver.removeOnPreDrawListener(this)
                Log.i("NothingLauncher", "First frame: ${SystemClock.uptimeMillis() - startupStartedAt}ms")
                return true
            }
        })
    }

    private fun hasInteractiveViewAt(view: View, x: Int, y: Int): Boolean {
        if (view.visibility != View.VISIBLE || view.width <= 0 || view.height <= 0) return false
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        if (x < location[0] || y < location[1] ||
            x >= location[0] + view.width || y >= location[1] + view.height) return false
        if (view is ViewGroup) {
            for (index in view.childCount - 1 downTo 0) {
                if (hasInteractiveViewAt(view.getChildAt(index), x, y)) return true
            }
            val structural = view.id == R.id.root || view.id == R.id.homeContainer ||
                view.id == R.id.homePager || view.id == R.id.homeGrid ||
                view.id == R.id.dockRecycler || view.id == R.id.widgetContainer ||
                view.id == R.id.pageIndicator || view.id == R.id.drawerContainer
            return !structural && (view.isClickable || view.isLongClickable)
        }
        return view.isClickable || view.isLongClickable
    }

    private fun setupInsets() {
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            windowInsets
        }
    }

    private fun setupClock() {
        val clock = findViewById<DotMatrixClockView>(R.id.clockView)
        clock.onMinuteTick = { updateDate() }
        findViewById<TextView>(R.id.weatherText).setOnClickListener {
            if (weatherState.permissionNeeded) requestWeatherPermission() else app.weatherRepository.refresh()
        }
        updateDate()
    }

    private fun setupButtons() {
        findViewById<View>(R.id.drawerHandle).setOnClickListener { openDrawer() }
        findViewById<View>(R.id.settingsLink).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.homeContainer).setOnLongClickListener { home.setEditing(true); true }
        findViewById<View>(R.id.homeClockWidget).setOnLongClickListener { home.setEditing(true); true }
        findViewById<View>(R.id.btnAddShortcut).setOnClickListener {
            AppPicker.show(this, apps, "Add shortcut") { home.addShortcut(it) }
        }
        findViewById<View>(R.id.btnAddWidget).setOnClickListener { showWidgetPicker(home.currentPage()) }
        findViewById<View>(R.id.btnAddPage).setOnClickListener { home.addPage() }
        findViewById<View>(R.id.btnRemovePage).setOnClickListener { home.removeCurrentPage() }
        findViewById<View>(R.id.btnMovePageLeft).setOnClickListener { home.moveCurrentPage(-1) }
        findViewById<View>(R.id.btnMovePageRight).setOnClickListener { home.moveCurrentPage(1) }
        findViewById<View>(R.id.btnDoneEdit).setOnClickListener { home.setEditing(false) }
    }

    private fun onAppsChanged(updated: List<AppEntry>) {
        val old = apps.associateBy { it.id }
        val newIds = updated.mapTo(mutableSetOf()) { it.id }
        updated.forEach { entry -> if (old[entry.id] != entry) app.iconEngine.invalidatePackage(entry.packageName) }
        old.keys.filter { it !in newIds }.forEach { key ->
            ComponentName.unflattenFromString(key)?.packageName?.let(app.iconEngine::invalidatePackage)
        }
        apps = updated
        discoveryReady = true
        // Evict/reload pack bitmaps before adapters bind their next icons.
        if (currentSettings.iconPack.isNotEmpty() || loadedPack != null) reloadIconPack()
        if (::home.isInitialized) {
            home.submit(apps, currentSettings)
            home.reconcile()
        }
        drawerFragment?.submit()
    }

    private fun onDiscoveryError() {
        val now = SystemClock.uptimeMillis()
        if (now - lastDiscoveryErrorAt < 5000L) return
        lastDiscoveryErrorAt = now
        Toast.makeText(this, "App list could not refresh; showing the last known apps", Toast.LENGTH_LONG).show()
    }

    private fun reloadIconPack() {
        val packId = currentSettings.iconPack
        val pack = if (packId.isEmpty()) null else try {
            val info = app.iconPackManager.discover().firstOrNull { it.packageName == packId }
            info?.let(app.iconPackManager::load)
        } catch (_: Throwable) { null }
        loadedPack = packId
        app.iconEngine.setIconPack(pack)
    }

    private fun applySettings() {
        animation.speed = currentSettings.animationSpeed
        app.iconEngine.setIconStyle(currentSettings.iconStyle)
        val packId = currentSettings.iconPack
        if (loadedPack != packId) reloadIconPack()
        ThemeManager.applyMain(this, currentSettings)
        val typeface = ThemeManager.typeface(this, currentSettings)
        findViewById<DotMatrixClockView>(R.id.clockView).apply {
            is24Hour = currentSettings.clock24Hour
            clockStyle = currentSettings.clockStyle
        }
        findViewById<View>(R.id.homeClockWidget).visibility =
            if (currentSettings.showHomeClock) View.VISIBLE else View.GONE
        listOf(R.id.dateDayText, R.id.dateText, R.id.weatherText, R.id.settingsLink, R.id.drawerHandle).forEach { id ->
            findViewById<TextView>(id)?.typeface = typeface
        }
        updateDate()
        if (discoveryReady) home.submit(apps, currentSettings)
        drawerFragment?.submit()
        if (currentSettings.showWeather && !weatherEnabledLast) app.weatherRepository.refresh()
        weatherEnabledLast = currentSettings.showWeather
        updateWeatherLine()
    }

    private fun updateDate() {
        val now = Date()
        val view = findViewById<TextView>(R.id.dateText) ?: return
        view.text = try {
            SimpleDateFormat(currentSettings.dateFormat, Locale.getDefault()).format(now)
        } catch (_: Throwable) {
            SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now)
        }
        findViewById<TextView>(R.id.dateDayText)?.text =
            SimpleDateFormat("d", Locale.getDefault()).format(now)
    }

    private fun updateWeatherLine() {
        val view = findViewById<TextView>(R.id.weatherText) ?: return
        if (!currentSettings.showWeather) {
            view.visibility = View.GONE
            return
        }
        view.visibility = View.VISIBLE
        view.text = if (weatherState.temperature != null) {
            "${weatherState.temperature}°  ${weatherState.description}" + if (weatherState.fromCache) "  · CACHED" else ""
        } else weatherState.description
    }

    private fun requestWeatherPermission() {
        locationPermission.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
    }

    private fun openDrawer() {
        if (drawerOpen) return
        val existing = supportFragmentManager.findFragmentByTag(DRAWER_TAG) as? AppDrawerFragment
        if (existing == null) {
            val fragment = AppDrawerFragment()
            supportFragmentManager.beginTransaction().add(R.id.drawerContainer, fragment, DRAWER_TAG).commitNow()
            drawerFragment = fragment
        } else drawerFragment = existing
        drawerOpen = true
        drawerFragment?.submit()
        animation.showDrawer(drawerContainer)
        drawerFragment?.animateSearch()
    }

    override fun closeDrawer() {
        if (!drawerOpen) return
        drawerOpen = false
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(drawerContainer.windowToken, 0)
        animation.hideDrawer(drawerContainer)
    }

    override fun drawerApps(): List<AppEntry> = apps
    override fun drawerSettings(): LauncherSettings = currentSettings
    override fun drawerIconEngine() = app.iconEngine
    override fun launchFromDrawer(app: AppEntry) { launchApp(app); closeDrawer() }
    override fun hideFromDrawer(entry: AppEntry) {
        lifecycleScope.launch {
            val saved = app.settingsStore.update { s -> s.copy(hiddenPackages = s.hiddenPackages + entry.packageName) }
            Toast.makeText(
                this@MainActivity,
                if (saved) "${entry.label} hidden from drawer" else "Hidden-app setting could not be saved",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun launchApp(appEntry: AppEntry) {
        AppLauncher.launch(this, appEntry)
    }

    private fun onEditModeChanged(value: Boolean) {
        editing = value
        findViewById<View>(R.id.editToolbar).visibility = if (value) View.VISIBLE else View.GONE
        findViewById<View>(R.id.trashZone).visibility = if (value) View.VISIBLE else View.GONE
    }

    private fun showWidgetPicker(page: Int) {
        val names = arrayOf("Clock", "Calendar", "Weather", "Battery", "Music", "Screen time", "System widget…")
        AlertDialog.Builder(this).setTitle("Add widget").setItems(names) { dialog, which ->
            if (which == names.lastIndex) {
                val id = systemWidgets.allocate()
                if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
                    Toast.makeText(this, "No widget ID could be allocated", Toast.LENGTH_SHORT).show()
                } else {
                    pendingWidgetPage = page
                    pendingWidgetId = id
                    pendingWidgetProvider = null
                    val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    try {
                        widgetPick.launch(intent)
                    } catch (_: Throwable) {
                        cancelPendingWidget()
                        Toast.makeText(this, "No system widget picker is available", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                val type = WidgetType.values()[which]
                val added = home.addWidget(page, WidgetPlacement(
                    UUID.randomUUID().toString(),
                    type.id,
                    span = 1
                ))
                if (!added) Toast.makeText(this, "Widget could not be saved", Toast.LENGTH_SHORT).show()
                if (type == WidgetType.WEATHER && added) requestWeatherPermission()
            }
            dialog.dismiss()
        }.show()
    }

    private fun showWidgetOptions(page: Int, placement: WidgetPlacement) {
        AlertDialog.Builder(this).setTitle("Widget")
            .setItems(arrayOf("Resize", "Remove", "Cancel")) { dialog, which ->
                when (which) {
                    0 -> home.resizeWidget(page, placement)
                    1 -> home.removeWidget(page, placement)
                }
                dialog.dismiss()
            }.show()
    }

    private fun handleWidgetAction(action: String) {
        when (action) {
            "weather" -> requestWeatherPermission()
            "usage" -> try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Throwable) {
                Toast.makeText(this, "Usage Access settings are unavailable", Toast.LENGTH_SHORT).show()
            }
            "notifications" -> try { startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) } catch (_: Throwable) {
                Toast.makeText(this, "Notification access settings are unavailable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun parcelableProvider(data: Intent?): ComponentName? {
        if (data == null) return null
        return try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                data.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName::class.java)
            } else {
                @Suppress("DEPRECATION")
                data.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER)
            }
        } catch (_: Throwable) { null }
    }

    private fun bindWidget(id: Int, provider: ComponentName): Boolean = try {
        systemWidgets.manager().bindAppWidgetIdIfAllowed(id, provider)
    } catch (_: Throwable) { false }

    private fun requestWidgetBind(id: Int, provider: ComponentName) {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        try { widgetBind.launch(intent) } catch (_: Throwable) {
            cancelPendingWidget()
            Toast.makeText(this, "Widget binding is unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun configureOrAddWidget() {
        val id = pendingWidgetId
        val info = systemWidgets.info(id)
        if (info == null) {
            cancelPendingWidget()
            Toast.makeText(this, "Widget could not be bound", Toast.LENGTH_SHORT).show()
            return
        }
        pendingWidgetProvider = info.provider
        if (info.configure != null) {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                .setComponent(info.configure)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            try { widgetConfigure.launch(intent) } catch (_: Throwable) {
                cancelPendingWidget()
                Toast.makeText(this, "Widget configuration is unavailable", Toast.LENGTH_SHORT).show()
            }
        } else addPendingWidget()
    }

    private fun addPendingWidget() {
        val id = pendingWidgetId
        val provider = pendingWidgetProvider
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || provider == null) {
            cancelPendingWidget()
            Toast.makeText(this, "Widget provider is unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        val added = home.addWidget(pendingWidgetPage, WidgetPlacement(
            id = UUID.randomUUID().toString(),
            type = WidgetType.SYSTEM.id,
            appWidgetId = id,
            provider = provider.flattenToString()
        ))
        if (!added) {
            systemWidgets.delete(id)
            Toast.makeText(this, "Widget could not be saved", Toast.LENGTH_SHORT).show()
        }
        clearPendingWidget()
    }

    private fun cancelPendingWidget() {
        val id = pendingWidgetId
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) systemWidgets.delete(id)
        clearPendingWidget()
    }

    private fun clearPendingWidget() {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
    }

    companion object {
        const val EXTRA_EDIT_MODE = "edit_mode"
        private const val DRAWER_TAG = "nothing_app_drawer"
        private const val STATE_WIDGET_PAGE = "widget_page"
        private const val STATE_WIDGET_ID = "widget_id"
        private const val STATE_WIDGET_PROVIDER = "widget_provider"
    }
}
