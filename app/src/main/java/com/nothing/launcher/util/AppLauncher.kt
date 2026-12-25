package com.nothing.launcher.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import com.nothing.launcher.model.AppEntry

object AppLauncher {
    fun launch(context: Context, app: AppEntry): Boolean = try {
        context.startActivity(app.launchIntent())
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "${app.label} is no longer available", Toast.LENGTH_SHORT).show()
        false
    } catch (_: SecurityException) {
        Toast.makeText(context, "Android blocked this app launch", Toast.LENGTH_SHORT).show()
        false
    } catch (_: Throwable) {
        Toast.makeText(context, "This app could not be opened", Toast.LENGTH_SHORT).show()
        false
    }

    fun appInfo(context: Context, packageName: String) {
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            Toast.makeText(context, "App info is unavailable for this package", Toast.LENGTH_SHORT).show()
        }
    }

    fun uninstall(context: Context, packageName: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DELETE,
                Uri.fromParts("package", packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            Toast.makeText(context, "This device does not support uninstall requests", Toast.LENGTH_SHORT).show()
        }
    }
}
