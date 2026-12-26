package com.nothing.launcher

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.lifecycleScope
import com.nothing.launcher.data.BackupManager
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.icon.IconPackManager
import com.nothing.launcher.model.AppEntry
import com.nothing.launcher.ui.AppPicker
import com.nothing.launcher.ui.LauncherAccessibilityService
import com.nothing.launcher.ui.LauncherApplication
import com.nothing.launcher.ui.ThemeManager
import com.nothing.launcher.util.DefaultLauncherHelper
import kotlinx.coroutines.launch

/** Sectioned settings: the main screen never becomes one giant settings scroll. */
class SettingsActivity : AppCompatActivity() {
    private lateinit var app: LauncherApplication
    private lateinit var root: FrameLayout
    private var current = LauncherSettings()
    private var section: String? = null
    private var rendered = false
    private var discovery: com.nothing.launcher.data.AppDiscoveryManager? = null

    private val backupCreate = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val ok = BackupManager.export(this@SettingsActivity, uri, app.settingsStore, app.layoutStore)
            Toast.makeText(this@SettingsActivity, if (ok) R.string.backup_done else R.string.backup_failed, Toast.LENGTH_SHORT).show()
        }
    }
    private val restoreOpen = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val ok = BackupManager.restore(this@SettingsActivity, uri, app.settingsStore, app.layoutStore)
            Toast.makeText(this@SettingsActivity, if (ok) R.string.restore_done else R.string.restore_failed, Toast.LENGTH_SHORT).show()
            if (ok) render()
        }
    }
    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Throwable) {}
        update { it.copy(wallpaper = "custom", wallpaperUri = uri.toString()) }
    }
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        app.weatherRepository.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as LauncherApplication
        section = intent.getStringExtra(EXTRA_SECTION)
        root = FrameLayout(this)
        setContentView(root)
        discovery = com.nothing.launcher.data.AppDiscoveryManager(context = this, onChanged = { })
        discovery?.refresh()
        lifecycleScope.launch {
            app.settingsStore.settings.collect { value ->
                current = value
                render()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        discovery?.refresh()
        if (rendered) render()
    }

    override fun onBackPressed() {
        if (section != null) {
            section = null
            render()
        } else super.onBackPressed()
    }

    private fun update(transform: (LauncherSettings) -> LauncherSettings) {
        lifecycleScope.launch {
            if (!app.settingsStore.update(transform)) {
                Toast.makeText(this@SettingsActivity, "Setting could not be saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun render() {
        if (!::root.isInitialized) return
        rendered = true
        root.removeAllViews()
        val dark = current.darkTheme
        root.setBackgroundColor(if (dark) Color.BLACK else Color.WHITE)
        if (section == null) showSections() else showSection(section!!)
    }

    private fun showSections() {
        val content = screen("SETTINGS", false)
        listOf(
            "home" to "Home Screen",
            "drawer" to "App Drawer",
            "icons" to "Icons",
            "clock" to "Clock & Date",
            "theme" to "Theme & Wallpaper",
            "gestures" to "Gestures",
            "hidden" to "Hidden Apps",
            "advanced" to "Advanced"
        ).forEach { (id, title) ->
            actionRow(content, title) { section = id; render() }
        }
        description(content, "Nothing Launcher · Nothing OS 3-inspired home with readable controls\nOriginal artwork and system sans are the defaults; changes apply live and are saved automatically.")
    }

    private fun showSection(id: String) {
        val title = when (id) {
            "home" -> "HOME SCREEN"
            "drawer" -> "APP DRAWER"
            "icons" -> "ICONS"
            "clock" -> "CLOCK & DATE"
            "theme" -> "THEME & WALLPAPER"
            "gestures" -> "GESTURES"
            "hidden" -> "HIDDEN APPS"
            else -> "ADVANCED"
        }
        val content = screen(title, true)
        when (id) {
            "home" -> homeSection(content)
            "drawer" -> drawerSection(content)
            "icons" -> iconsSection(content)
            "clock" -> clockSection(content)
            "theme" -> themeSection(content)
            "gestures" -> gesturesSection(content)
            "hidden" -> hiddenSection(content)
            "advanced" -> advancedSection(content)
        }
    }

    private fun homeSection(content: LinearLayout) {
        seekRow(content, "Icon size", current.iconSizeDp, 40, 80, "dp") { update { s -> s.copy(iconSizeDp = it) } }
        seekRow(content, "Home grid columns", current.homeColumns, 4, 5, "") { update { s -> s.copy(homeColumns = it) } }
        seekRow(content, "Home grid rows", current.homeRows, 3, 6, "") { update { s -> s.copy(homeRows = it) } }
        seekRow(content, "Dock slots", current.dockCount, 4, 5, "") { update { s -> s.copy(dockCount = it) } }
        switchRow(content, "Home app labels", current.homeLabels) { update { s -> s.copy(homeLabels = it) } }
        switchRow(content, "Dock labels", current.dockLabels) { update { s -> s.copy(dockLabels = it) } }
        actionRow(content, "Configure dock, shortcuts and pages") {
            startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT_MODE, true))
        }
        description(content, "Long-press the home screen to edit. Drag icons between cells or page edges; drag to the remove zone to delete.")
    }

    private fun drawerSection(content: LinearLayout) {
        seekRow(content, "Drawer grid columns", current.drawerColumns, 4, 5, "") { update { s -> s.copy(drawerColumns = it) } }
        switchRow(content, "Sort alphabetically", current.drawerSort) { update { s -> s.copy(drawerSort = it) } }
        actionRow(content, "Manage hidden applications") { section = "hidden"; render() }
        description(content, "The drawer queries Android's real LAUNCHER activities. Search matches labels and package names literally, including special characters.")
    }

    private fun iconsSection(content: LinearLayout) {
        choiceRow(content, "Icon style", if (current.iconStyle == "monochrome") "Monochrome circles" else "Original artwork in circles",
            listOf("original" to "Original artwork in circles", "monochrome" to "Monochrome circles (grayscale)")) {
            update { s -> s.copy(iconStyle = it) }
        }
        val packs = app.iconPackManager.discover()
        val options = mutableListOf("" to "Installed app artwork (built-in)")
        packs.forEach { options.add(it.packageName to it.label) }
        val selected = options.firstOrNull { it.first == current.iconPack }?.second ?: "Installed app artwork (built-in)"
        choiceRow(content, "Icon pack", selected, options) { update { s -> s.copy(iconPack = it) } }
        description(content, "Original installed artwork is the default and is clipped to circular backgrounds. Monochrome is an optional grayscale treatment of the same artwork. Geometric symbols and monograms are fallbacks only. Standard appfilter.xml icon packs are supported; missing entries fall back safely.")
    }

    private fun clockSection(content: LinearLayout) {
        switchRow(content, "24-hour clock", current.clock24Hour) { update { s -> s.copy(clock24Hour = it) } }
        val clockStyles = listOf(
            "analog" to "Analog (Nothing OS 3 default)",
            "solid" to "Digital (readable)",
            "dots" to "Dot matrix (optional)"
        )
        choiceRow(content, "Clock style", clockStyles.firstOrNull { it.first == current.clockStyle }?.second ?: "Analog", clockStyles) {
            update { s -> s.copy(clockStyle = it) }
        }
        switchRow(content, "Show clock and date on home", current.showHomeClock) {
            update { s -> s.copy(showHomeClock = it) }
        }
        val dates = listOf(
            "EEE, d MMM" to "Tue, 25 Dec",
            "EEEE, d MMMM" to "Tuesday, 25 December",
            "yyyy-MM-dd" to "2026-12-25",
            "dd/MM/yyyy" to "25/12/2026"
        )
        choiceRow(content, "Date format", dates.firstOrNull { it.first == current.dateFormat }?.second ?: current.dateFormat, dates) {
            update { s -> s.copy(dateFormat = it) }
        }
        choiceRow(content, "Interface font", if (current.font == "doto") "Doto dot matrix (optional)" else "System sans (readable)",
            listOf("system" to "System sans (readable)", "doto" to "Doto dot matrix (optional)")) { update { s -> s.copy(font = it) } }
        switchRow(content, "Show weather line", current.showWeather) { enabled ->
            update { s -> s.copy(showWeather = enabled) }
            if (enabled) locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        }
        description(content, "Analog is the default for the selected Nothing OS 3 direction; digital and dot matrix remain optional. The clock updates from ACTION_TIME_TICK once per minute—no polling loop. Doto is bundled under the SIL Open Font License.")
    }

    private fun themeSection(content: LinearLayout) {
        switchRow(content, "Dark drawer and surfaces", current.darkTheme) { update { s -> s.copy(darkTheme = it) } }
        val wallpapers = listOf(
            "stock" to "Nothing OS 3-inspired blue",
            "plain" to "Plain monochrome",
            "dots" to "Dot field",
            "grid" to "Geometric grid",
            "system" to "System wallpaper",
            "custom" to "Choose image…"
        )
        choiceRow(content, "Wallpaper", wallpapers.firstOrNull { it.first == current.wallpaper }?.second ?: "Nothing OS 3-inspired blue", wallpapers) { value ->
            if (value == "custom") wallpaperPicker.launch(arrayOf("image/*"))
            else update { s -> s.copy(wallpaper = value) }
        }
        actionRow(content, "Open system wallpaper chooser") {
            try { startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) } catch (_: Throwable) {
                Toast.makeText(this, "No system wallpaper chooser is available", Toast.LENGTH_SHORT).show()
            }
        }
        description(content, "System wallpaper uses Android's SHOW_WALLPAPER window flag. Custom images receive only a persisted read URI grant; no broad storage permission is requested.")
    }

    private fun gesturesSection(content: LinearLayout) {
        switchRow(content, "Swipe up: open app drawer", current.swipeUp) { update { s -> s.copy(swipeUp = it) } }
        switchRow(content, "Swipe down: notifications", current.swipeDown) { enabled ->
            update { s -> s.copy(swipeDown = enabled) }
            if (enabled && !LauncherAccessibilityService.isEnabled(this)) {
                Toast.makeText(this, R.string.notifications_unavailable, Toast.LENGTH_LONG).show()
                openAccessibilitySettings()
            }
        }
        switchRow(content, "Double-tap: lock screen", current.doubleTapLock) { enabled ->
            update { s -> s.copy(doubleTapLock = enabled) }
            if (enabled && !LauncherAccessibilityService.isEnabled(this)) {
                Toast.makeText(this, R.string.lock_unavailable, Toast.LENGTH_LONG).show()
                openAccessibilitySettings()
            }
        }
        switchRow(content, "Double-tap: open selected app", current.doubleTapApp) { update { s -> s.copy(doubleTapApp = it) } }
        actionRow(content, "Choose double-tap app") {
            AppPicker.show(this, discovery?.apps ?: emptyList(), "Double-tap app") { appEntry ->
                update { s -> s.copy(doubleTapApp = true, doubleTapComponent = appEntry.id) }
            }
        }
        switchRow(content, "Pinch: enter home edit mode", current.pinchEdit) { update { s -> s.copy(pinchEdit = it) } }
        actionRow(content, if (LauncherAccessibilityService.isEnabled(this)) "Accessibility gesture service: ON" else "Enable accessibility gesture service") {
            openAccessibilitySettings()
        }
        actionRow(content, "Enable music notification access") {
            try { startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) } catch (_: Throwable) {
                Toast.makeText(this, "Notification access settings are unavailable", Toast.LENGTH_SHORT).show()
            }
        }
        description(content, "Android does not allow an ordinary launcher to pull down the system shade or lock the device. Those two optional gestures require the user-enabled Accessibility service. Swipe up, double-tap app, and pinch work without it. EMUI may add its own confirmation screens.")
    }

    private fun hiddenSection(content: LinearLayout) {
        val apps = discovery?.apps ?: emptyList()
        if (apps.isEmpty()) description(content, "No launchable apps were found.")
        apps.forEach { appEntry ->
            switchRow(content, appEntry.label, appEntry.packageName in current.hiddenPackages) { hidden ->
                update { s ->
                    val set = s.hiddenPackages.toMutableSet()
                    if (hidden) set.add(appEntry.packageName) else set.remove(appEntry.packageName)
                    s.copy(hiddenPackages = set)
                }
            }
        }
        description(content, "Hidden packages stay installed and can still be opened by an existing shortcut; they are omitted from drawer search and browsing.")
    }

    private fun advancedSection(content: LinearLayout) {
        choiceRow(content, "Animation speed", when (current.animationSpeed) { 0 -> "Off"; 1 -> "Reduced"; else -> "Standard" },
            listOf(0 to "Off", 1 to "Reduced", 2 to "Standard").map { it.first.toString() to it.second }) {
            update { s -> s.copy(animationSpeed = it.toInt()) }
        }
        actionRow(content, "Backup settings and layout") { backupCreate.launch("nothing-launcher-backup.json") }
        actionRow(content, "Restore settings and layout") { restoreOpen.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        actionRow(content, "Set as default home app") { DefaultLauncherHelper.request(this) }
        actionRow(content, "Reset launcher layout") {
            AlertDialog.Builder(this).setTitle("Reset launcher layout?")
                .setMessage("Settings are kept. Pages, shortcuts, dock and widgets will be reset.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset") { _, _ ->
                    val saved = app.layoutStore.replace(com.nothing.launcher.model.LauncherLayout())
                    if (saved) startActivity(Intent(this, MainActivity::class.java))
                    else Toast.makeText(this, "Layout could not be reset", Toast.LENGTH_SHORT).show()
                }.show()
        }
        description(content, "Backup uses Android's Storage Access Framework and a versioned JSON schema. Layout writes are atomic. No background service, wake lock, root access, or Google Play Services is used.")
    }

    private fun openAccessibilitySettings() {
        try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Throwable) {
            Toast.makeText(this, "Accessibility settings are unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun screen(title: String, back: Boolean): LinearLayout {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        if (back) actionView(outer, "‹  ALL SETTINGS") { section = null; render() }
        outer.addView(TextView(this).apply {
            text = title; textSize = 24f; setTextColor(foreground()); typeface = ThemeManager.typeface(this@SettingsActivity, current)
            letterSpacing = 0.1f; setPadding(0, dp(12), 0, dp(20))
        })
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        outer.addView(scroll)
        root.addView(outer)
        return content
    }

    private fun actionRow(parent: LinearLayout, title: String, onClick: () -> Unit) {
        actionView(parent, title, onClick)
        divider(parent)
    }

    private fun actionView(parent: LinearLayout, title: String, onClick: () -> Unit) {
        parent.addView(Button(this).apply {
            text = title; gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setTextColor(foreground()); setBackgroundColor(Color.TRANSPARENT)
            typeface = ThemeManager.typeface(this@SettingsActivity, current); textSize = 14f
            minHeight = dp(52); setOnClickListener { onClick() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun switchRow(parent: LinearLayout, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(56)
        }
        row.addView(TextView(this).apply {
            text = title; textSize = 14f; setTextColor(foreground()); typeface = ThemeManager.typeface(this@SettingsActivity, current)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(SwitchCompat(this).apply {
            isChecked = checked
            thumbTintList = ColorStateList.valueOf(foreground())
            trackTintList = ColorStateList.valueOf(if (current.darkTheme) Color.rgb(80, 80, 80) else Color.rgb(190, 190, 190))
            setOnCheckedChangeListener { _, value -> onChange(value) }
        })
        parent.addView(row)
        divider(parent)
    }

    private fun seekRow(parent: LinearLayout, title: String, value: Int, min: Int, max: Int, suffix: String, onChange: (Int) -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(10)) }
        val valueView = TextView(this).apply {
            text = "$title  ·  $value$suffix"; textSize = 14f; setTextColor(foreground())
            typeface = ThemeManager.typeface(this@SettingsActivity, current)
        }
        box.addView(valueView)
        box.addView(SeekBar(this).apply {
            this.max = max - min; progress = value - min
            progressTintList = ColorStateList.valueOf(foreground())
            thumbTintList = ColorStateList.valueOf(foreground())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) valueView.text = "$title  ·  ${progress + min}$suffix"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) { onChange((seekBar?.progress ?: 0) + min) }
            })
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        parent.addView(box)
        divider(parent)
    }

    private fun choiceRow(parent: LinearLayout, title: String, selected: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
        actionRow(parent, "$title\n$selected") {
            val labels = options.map { it.second }.toTypedArray()
            val checked = options.indexOfFirst { it.second == selected }.coerceAtLeast(0)
            AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(labels, checked) { dialog, which ->
                onPick(options[which].first)
                dialog.dismiss()
            }.setNegativeButton("Cancel", null).show()
        }
    }

    private fun description(parent: LinearLayout, value: String) {
        parent.addView(TextView(this).apply {
            text = value; textSize = 12f; setTextColor(secondary()); typeface = ThemeManager.typeface(this@SettingsActivity, current)
            setLineSpacing(dp(4).toFloat(), 1f); setPadding(0, dp(18), 0, dp(18))
        })
    }

    private fun divider(parent: LinearLayout) {
        parent.addView(View(this).apply {
            setBackgroundColor(if (current.darkTheme) Color.rgb(42, 42, 42) else Color.rgb(224, 224, 224))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })
    }

    private fun foreground() = if (current.darkTheme) Color.WHITE else Color.BLACK
    private fun secondary() = if (current.darkTheme) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object { const val EXTRA_SECTION = "section" }
}
