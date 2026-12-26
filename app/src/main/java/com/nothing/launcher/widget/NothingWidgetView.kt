package com.nothing.launcher.widget

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Process
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.model.WidgetType
import com.nothing.launcher.ui.DotMatrixClockView
import com.nothing.launcher.ui.MusicSessionStore
import com.nothing.launcher.ui.ThemeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Monochrome, geometric custom widgets backed by real Android/system data. */
class NothingWidgetView(
    context: Context,
    val type: WidgetType,
    private val settings: LauncherSettings,
    private val weather: WeatherRepository,
    private val actions: Actions
) : LinearLayout(context) {

    interface Actions {
        fun weatherPermission()
        fun usageAccess()
        fun notificationAccess()
    }

    private companion object { const val USAGE_OPS = "android:usage_stats" }

    private val surfaceColor = ThemeManager.homeSurfaceColor(settings)
    private val foregroundColor = ThemeManager.homeOnSurfaceColor(settings)
    private val secondaryColor = if (foregroundColor == Color.WHITE) Color.rgb(158, 158, 158) else Color.rgb(80, 80, 80)
    private val typeface: Typeface = ThemeManager.typeface(context, settings)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var weatherJob: Job? = null
    private var batteryRegistered = false
    private var dayRegistered = false
    private var musicListener: (() -> Unit)? = null
    private var mediaCallback: MediaController.Callback? = null
    private var observedController: MediaController? = null
    private var lastDay = -1
    private var calendarBox: LinearLayout? = null
    private var weatherText: TextView? = null
    private var batteryText: TextView? = null
    private var batteryBar: DotBarView? = null
    private var musicTitle: TextView? = null
    private var musicArtist: TextView? = null
    private var musicButton: Button? = null
    private var screenText: TextView? = null
    private var dateView: TextView? = null

    var editMode: Boolean = false
        set(value) { field = value; updateRootClick() }
    var onEditClick: (() -> Unit)? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra("level", -1) ?: -1
            val scale = intent?.getIntExtra("scale", 100) ?: 100
            if (level >= 0 && scale > 0) updateBattery(level * 100f / scale)
        }
    }

    private val dayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            if (day != lastDay) populateCalendar()
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = when (type) {
            WidgetType.CLOCK -> "Clock widget"
            WidgetType.CALENDAR -> "Calendar widget"
            WidgetType.WEATHER -> "Weather widget"
            WidgetType.BATTERY -> "Battery widget"
            WidgetType.MUSIC -> "Music widget"
            WidgetType.SCREEN_TIME -> "Screen time widget"
            WidgetType.SYSTEM -> "System widget"
        }
        setPadding(dp(14), dp(12), dp(14), dp(12))
        minimumHeight = dp(132)
        val background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(surfaceColor)
            setStroke(dp(1), if (foregroundColor == Color.WHITE) Color.rgb(62, 62, 62) else Color.rgb(214, 214, 214))
        }
        if (type == WidgetType.CLOCK && settings.clockStyle == "analog") setBackground(null)
        else setBackground(background)
        when (type) {
            WidgetType.CLOCK -> buildClock()
            WidgetType.CALENDAR -> buildCalendar()
            WidgetType.WEATHER -> buildWeather()
            WidgetType.BATTERY -> buildBattery()
            WidgetType.MUSIC -> buildMusic()
            WidgetType.SCREEN_TIME -> buildScreenTime()
            WidgetType.SYSTEM -> Unit
        }
        updateRootClick()
    }

    private fun buildClock() {
        if (settings.clockStyle != "analog") addView(label("LOCAL TIME"))
        val clock = DotMatrixClockView(context).apply {
            is24Hour = settings.clock24Hour
            clockStyle = settings.clockStyle
            dotColor = foregroundColor
            accentColor = ThemeManager.accent(settings)
            clockBackgroundColor = surfaceColor
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT,
                dp(if (settings.clockStyle == "analog") 144 else 88))
            onMinuteTick = { dateView?.text = currentDate() }
        }
        addView(clock)
        dateView = text(currentDate(), 12, secondaryColor)
        addView(dateView)
    }

    private fun currentDate(): String = try {
        SimpleDateFormat(settings.dateFormat, Locale.getDefault()).format(Date())
    } catch (_: Throwable) { SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()) }

    private fun buildCalendar() {
        addView(label("CALENDAR"))
        calendarBox = LinearLayout(context).apply { orientation = VERTICAL }
        addView(calendarBox, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        populateCalendar()
    }

    private fun populateCalendar() {
        val box = calendarBox ?: return
        box.removeAllViews()
        val now = Calendar.getInstance()
        lastDay = now.get(Calendar.DAY_OF_YEAR)
        box.addView(text(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(now.time), 14, foregroundColor))
        val grid = GridLayout(context).apply { columnCount = 7; rowCount = 7 }
        listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
            grid.addView(text(day, 10, secondaryColor), GridLayout.LayoutParams().apply { width = 0; height = dp(24); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
        val month = now.clone() as Calendar
        month.set(Calendar.DAY_OF_MONTH, 1)
        val offset = month.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (cell in 0 until 42) {
            val day = cell - offset + 1
            val value = if (day in 1..days) day.toString() else ""
            val view = text(value, 11, if (day == now.get(Calendar.DAY_OF_MONTH)) foregroundColor else secondaryColor)
            view.gravity = Gravity.CENTER
            if (day == now.get(Calendar.DAY_OF_MONTH) && value.isNotEmpty()) {
                view.setBackground(GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(1), foregroundColor)
                })
            }
            grid.addView(view, GridLayout.LayoutParams().apply {
                width = 0; height = dp(25); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            })
        }
        box.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun buildWeather() {
        addView(label("WEATHER"))
        weatherText = text("LOADING WEATHER…", 18, foregroundColor)
        addView(weatherText)
        addView(text("Tap to refresh · Open-Meteo", 10, secondaryColor))
    }

    private fun buildBattery() {
        addView(label("BATTERY"))
        batteryText = text("—", 28, foregroundColor)
        addView(batteryText)
        batteryBar = DotBarView(context).apply {
            barColor = foregroundColor
            trackColor = if (settings.darkTheme) Color.rgb(64, 64, 64) else Color.rgb(208, 208, 208)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(16))
        }
        addView(batteryBar)
    }

    private fun buildMusic() {
        addView(label("MUSIC"))
        musicTitle = text("NO MEDIA SESSION", 14, foregroundColor)
        musicArtist = text("Enable notification access for controls", 10, secondaryColor)
        musicButton = button("ENABLE")
        musicButton?.setOnClickListener {
            val controller = MusicSessionStore.controller
            if (controller == null) actions.notificationAccess()
            else try {
                if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) controller.transportControls.pause()
                else controller.transportControls.play()
            } catch (_: Throwable) { handleMediaFailure() }
        }
        addView(musicTitle)
        addView(musicArtist)
        val controls = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }
        controls.addView(button("PREV").apply {
            setOnClickListener {
                val controller = MusicSessionStore.controller
                if (controller == null) actions.notificationAccess()
                else try { controller.transportControls.skipToPrevious() } catch (_: Throwable) { handleMediaFailure() }
            }
        })
        controls.addView(musicButton)
        controls.addView(button("NEXT").apply {
            setOnClickListener {
                val controller = MusicSessionStore.controller
                if (controller == null) actions.notificationAccess()
                else try { controller.transportControls.skipToNext() } catch (_: Throwable) { handleMediaFailure() }
            }
        })
        addView(controls)
    }

    private fun buildScreenTime() {
        addView(label("SCREEN TIME"))
        screenText = text("—", 24, foregroundColor)
        addView(screenText)
        addView(text("Today · Usage Access", 10, secondaryColor))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        when (type) {
            WidgetType.WEATHER -> {
                weatherJob = scope.launch {
                    weather.state.collect { state ->
                        weatherText?.text = if (state.temperature != null) {
                            "${state.temperature}°  ${state.description}" + if (state.fromCache) "  · CACHED" else ""
                        } else state.description
                    }
                }
                weather.refresh()
            }
            WidgetType.BATTERY -> {
                try {
                    val sticky = ContextCompat.registerReceiver(context, batteryReceiver,
                        IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
                    batteryRegistered = true
                    if (sticky != null) batteryReceiver.onReceive(context, sticky)
                } catch (_: Throwable) { batteryRegistered = false }
            }
            WidgetType.CALENDAR -> {
                try {
                    ContextCompat.registerReceiver(context, dayReceiver,
                        IntentFilter(Intent.ACTION_TIME_TICK), ContextCompat.RECEIVER_NOT_EXPORTED)
                    dayRegistered = true
                } catch (_: Throwable) { dayRegistered = false }
            }
            WidgetType.MUSIC -> {
                val listener: () -> Unit = { updateMusic() }
                musicListener = listener
                MusicSessionStore.addListener(listener)
                MusicSessionStore.refresh(context)
                updateMusic()
            }
            WidgetType.SCREEN_TIME -> updateScreenTime()
            else -> Unit
        }
    }

    override fun onDetachedFromWindow() {
        weatherJob?.cancel()
        weatherJob = null
        if (batteryRegistered) try { context.unregisterReceiver(batteryReceiver) } catch (_: Throwable) {}
        batteryRegistered = false
        if (dayRegistered) try { context.unregisterReceiver(dayReceiver) } catch (_: Throwable) {}
        dayRegistered = false
        musicListener?.let(MusicSessionStore::removeListener)
        mediaCallback?.let { callback ->
            try { observedController?.unregisterCallback(callback) } catch (_: Throwable) {}
        }
        mediaCallback = null
        observedController = null
        musicListener = null
        super.onDetachedFromWindow()
    }

    private fun handleMediaFailure() {
        MusicSessionStore.refresh(context)
        updateMusic()
    }

    private fun updateBattery(percent: Float) {
        batteryText?.text = "${percent.toInt()}%"
        batteryBar?.progress = percent / 100f
    }

    private fun updateMusic() {
        val controller = MusicSessionStore.controller
        mediaCallback?.let { old ->
            try { observedController?.unregisterCallback(old) } catch (_: Throwable) {}
        }
        mediaCallback = null
        observedController = null
        if (controller == null) {
            musicTitle?.text = "NO MEDIA SESSION"
            musicArtist?.text = "Enable notification access for controls"
            musicButton?.text = "ENABLE"
            return
        }
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) { bindMetadata(controller) }
            override fun onPlaybackStateChanged(state: PlaybackState?) { bindPlayback(controller) }
        }
        try {
            mediaCallback = callback
            observedController = controller
            controller.registerCallback(callback)
            bindMetadata(controller)
            bindPlayback(controller)
        } catch (_: Throwable) {
            mediaCallback = null
            observedController = null
            musicTitle?.text = "MEDIA SESSION UNAVAILABLE"
            musicArtist?.text = "Notification access may have been revoked"
            musicButton?.text = "ENABLE"
        }
    }

    private fun bindMetadata(controller: MediaController) {
        try {
            val metadata = controller.metadata
            musicTitle?.text = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "UNKNOWN TRACK"
            musicArtist?.text = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "MEDIA CONTROLS"
        } catch (_: Throwable) {
            musicTitle?.text = "MEDIA SESSION UNAVAILABLE"
        }
    }

    private fun bindPlayback(controller: MediaController) {
        try {
            musicButton?.text = if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) "PAUSE" else "PLAY"
        } catch (_: Throwable) {
            musicButton?.text = "ENABLE"
        }
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        return try {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(USAGE_OPS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) { false }
    }

    private fun updateScreenTime() {
        if (!hasUsageAccess()) {
            screenText?.text = "ACCESS NEEDED"
            return
        }
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val total = try {
            val stats = manager?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, System.currentTimeMillis())
            stats?.sumOf { it.totalTimeInForeground } ?: 0L
        } catch (_: Throwable) { 0L }
        screenText?.text = formatDuration(total)
    }

    private fun formatDuration(millis: Long): String {
        val minutes = millis / 60000L
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }

    private fun updateRootClick() {
        if (editMode) {
            setOnClickListener { onEditClick?.invoke() }
            isClickable = true
        } else when (type) {
            WidgetType.WEATHER -> setOnClickListener {
                if (weather.state.value.permissionNeeded) actions.weatherPermission() else weather.refresh()
            }
            WidgetType.SCREEN_TIME -> setOnClickListener {
                if (hasUsageAccess()) updateScreenTime() else actions.usageAccess()
            }
            WidgetType.MUSIC -> setOnClickListener {
                if (MusicSessionStore.controller == null) actions.notificationAccess()
            }
            else -> setOnClickListener(null)
        }
    }

    private fun label(value: String) = text(value, 10, secondaryColor).apply { letterSpacing = 0.06f }
    private fun text(value: String, size: Int, color: Int): TextView = TextView(context).apply {
        text = value; textSize = size.toFloat(); setTextColor(color); typeface = this@NothingWidgetView.typeface
        gravity = Gravity.CENTER_HORIZONTAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
    }
    private fun button(value: String): Button = Button(context).apply {
        text = value; setTextColor(foregroundColor); setBackgroundColor(Color.TRANSPARENT)
        typeface = this@NothingWidgetView.typeface; textSize = 10f
        minWidth = 0; setPadding(dp(5), 0, dp(5), 0)
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, dp(36))
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
