package com.nothing.launcher.util

import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

object DefaultLauncherHelper {
    fun isDefault(context: Context): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val manager = context.getSystemService(RoleManager::class.java)
                if (manager?.isRoleAvailable(RoleManager.ROLE_HOME) == true && manager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    return true
                }
                // EMUI can report the role inconsistently; fall through to HOME resolution.
            }
        } catch (_: Throwable) {
            // RoleManager is optional/OEM-dependent; HOME resolution below is authoritative.
        }
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addCategory(Intent.CATEGORY_DEFAULT)
            val info = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            info?.activityInfo?.packageName == context.packageName
        } catch (_: Throwable) { false }
    }

    fun request(activity: Activity) {
        try {
            val intent = if (Build.VERSION.SDK_INT >= 29) {
                val manager = activity.getSystemService(RoleManager::class.java)
                if (manager?.isRoleAvailable(RoleManager.ROLE_HOME) == true) {
                    manager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                } else null
            } else null
            activity.startActivity(intent ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addCategory(Intent.CATEGORY_DEFAULT))
        } catch (_: ActivityNotFoundException) {
            openSettings(activity)
        } catch (_: Throwable) {
            openSettings(activity)
        }
    }

    fun openSettings(context: Context) {
        try { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Throwable) {
            try { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
        }
    }
}
