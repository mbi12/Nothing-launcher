package com.nothing.launcher.ui

import android.app.Application
import android.content.Intent
import android.os.Process
import android.util.Log
import com.nothing.launcher.MainActivity
import com.nothing.launcher.data.LayoutStore
import com.nothing.launcher.data.SettingsStore
import com.nothing.launcher.icon.IconEngine
import com.nothing.launcher.icon.IconPackManager
import com.nothing.launcher.widget.WeatherRepository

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
                Log.e("NothingLauncher", "Uncaught exception; layout was atomically persisted", error)
                val prefs = getSharedPreferences("crash_recovery", MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val recent = prefs.getLong("last_crash", 0L)
                val count = if (now - recent < 10000L) prefs.getInt("count", 0) + 1 else 1
                prefs.edit().putLong("last_crash", now).putInt("count", count).apply()
                if (count <= 3) {
                    val intent = Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(intent)
                }
            } catch (recoveryError: Throwable) {
                Log.e("NothingLauncher", "Crash recovery failed", recoveryError)
            }
            // Do not enter a crash loop. The next normal launch reads the last atomic layout.
            Process.killProcess(Process.myPid())
        }
    }
}
