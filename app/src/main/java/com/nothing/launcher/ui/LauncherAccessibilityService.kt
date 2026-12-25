package com.nothing.launcher.ui

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/** Optional, user-enabled service for actions Android does not expose to launchers. */
class LauncherAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* No content is collected. */ }
    override fun onInterrupt() {}
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    companion object {
        @Volatile private var instance: LauncherAccessibilityService? = null

        fun isEnabled(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
                enabled?.split(':')?.any {
                    ComponentName.unflattenFromString(it) == ComponentName(context, LauncherAccessibilityService::class.java)
                } == true || instance != null
            } catch (_: Throwable) { instance != null }
        }

        fun notifications(context: Context): Boolean {
            val service = instance ?: return false
            return try { service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) } catch (_: Throwable) { false }
        }

        fun lock(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < 28) return false
            val service = instance ?: return false
            return try { service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) } catch (_: Throwable) { false }
        }
    }
}
