package com.nothing.launcher.ui

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.os.Process
import android.util.Log
import com.nothing.launcher.MainActivity
import com.nothing.launcher.data.LayoutStore
import com.nothing.launcher.data.SettingsStore
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.icon.IconPackManager
import com.nothing.launcher.widget.WeatherRepository
import kotlin.system.exitProcess

class LauncherApplication : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var layoutStore: LayoutStore
        private set
    lateinit var iconEngine: IconEngine
        private set
    lateinit var iconPackManager: IconPackManager
        private set
    lateinit var weatherRepository: WeatherRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        layoutStore = LayoutStore(this)
        iconEngine = IconEngine(this)
        iconPackManager = IconPackManager(this)
        weatherRepository = WeatherRepository(this)
        installCrashRecovery()
    }

    private fun installCrashRecovery() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                Log.e("NothingLauncher", "Uncaught exception; last validated layout remains on disk", error)
                if (shouldRestart()) scheduleRestart()
            } catch (recoveryError: Throwable) {
                Log.e("NothingLauncher", "Crash recovery failed", recoveryError)
            }
            // Preserve Android's normal crash reporting/termination behavior. The one-shot
            // alarm is only a best-effort restart; it is not a service or a polling loop.
            try {
                if (original != null) original.uncaughtException(thread, error)
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } catch (terminalError: Throwable) {
                Log.e("NothingLauncher", "Default crash handler failed", terminalError)
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    private fun shouldRestart(): Boolean {
        val preferences = getSharedPreferences("crash_recovery", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val previous = preferences.getLong("last_crash", 0L)
        val withinWindow = previous > 0L && now >= previous && now - previous < CRASH_WINDOW_MS
        val count = (if (withinWindow) preferences.getInt("count", 0) else 0) + 1
        val saved = preferences.edit().putLong("last_crash", now).putInt("count", count).commit()
        return saved && count <= MAX_RESTARTS
    }

    private fun scheduleRestart() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pending = PendingIntent.getActivity(
            this,
            RESTART_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = getSystemService(AlarmManager::class.java)
            ?: throw IllegalStateException("AlarmManager unavailable")
        // Inexact set() needs no exact-alarm permission. OEM background-launch policy can
        // still veto it, which is why this is documented as best-effort recovery.
        alarm.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + RESTART_DELAY_MS, pending)
    }

    companion object {
        private const val CRASH_WINDOW_MS = 60_000L
        private const val MAX_RESTARTS = 3
        private const val RESTART_DELAY_MS = 1_500L
        private const val RESTART_REQUEST_CODE = 0x4E4F
    }
}
