package com.nothing.launcher.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.util.Log
import com.nothing.launcher.model.AppEntry
import java.text.Collator
import java.util.Locale

/** Discovers real LAUNCHER activities and refreshes on package add/remove/replace. */
class AppDiscoveryManager(
    private val context: Context,
    private val onChanged: (List<AppEntry>) -> Unit
) {
    private val pm = context.packageManager
    @Volatile var apps: List<AppEntry> = emptyList()
        private set
    private var registered = false
    @Volatile private var hasSuccessfulRefresh = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.data?.schemeSpecificPart == context?.packageName) return
            refresh()
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(receiver, filter)
            }
            registered = true
        } catch (t: Throwable) {
            Log.w(TAG, "Package receiver could not be registered", t)
            registered = false
        }
        refresh()
    }

    fun unregister() {
        if (!registered) return
        try { context.unregisterReceiver(receiver) } catch (_: Throwable) {}
        registered = false
    }

    @Synchronized
    fun refresh() {
        try {
            refreshInternal()
        } catch (t: Throwable) {
            // Keep the last good list on an OEM/package-visibility failure.
            Log.w(TAG, "Package discovery failed; retaining last good list", t)
            if (hasSuccessfulRefresh) try { onChanged(apps) } catch (_: Throwable) {}
        }
    }

    @Synchronized
    private fun refreshInternal() {
        val found = linkedMapOf<String, AppEntry>()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flags = if (Build.VERSION.SDK_INT >= 33) {
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
        } else {
            @Suppress("DEPRECATION")
            null
        }
        val resolved = if (flags != null) {
            pm.queryIntentActivities(intent, flags)
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
        resolved.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            if (activity.packageName == context.packageName) return@forEach
            val label = try {
                info.loadLabel(pm)?.toString()?.ifBlank { activity.packageName } ?: activity.packageName
            } catch (_: Throwable) { activity.packageName }
            val categories = mutableListOf<String>()
            val filter = info.filter
            if (filter != null) {
                val count = filter.countCategories()
                for (i in 0 until count) filter.getCategory(i)?.let(categories::add)
            }
            val updatedAt = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(activity.packageName, 0).lastUpdateTime
            } catch (_: Throwable) { 0L }
            val entry = AppEntry(activity.packageName, activity.name, label, categories, updatedAt)
            found[entry.id] = entry
        }
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        apps = found.values.sortedWith(compareBy(collator) { it.label })
        hasSuccessfulRefresh = true
        onChanged(apps)
    }

    fun find(component: String): AppEntry? {
        val parsed = ComponentName.unflattenFromString(component) ?: return null
        apps.firstOrNull { it.packageName == parsed.packageName && it.className == parsed.className }?.let { return it }
        // Dock defaults may intentionally point to a real non-LAUNCHER system activity.
        return try {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.getActivityInfo(parsed, PackageManager.ComponentInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(parsed, 0)
            }
            val label = try { info.loadLabel(pm).toString() } catch (_: Throwable) { parsed.className }
            AppEntry(parsed.packageName, parsed.className, label)
        } catch (_: Throwable) { null }
    }

    fun isInstalled(component: String): Boolean = find(component) != null

    fun resolveIntent(intent: Intent): AppEntry? {
        return try {
            val flags = if (Build.VERSION.SDK_INT >= 33) {
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            } else null
            val info = if (flags != null) {
                pm.queryIntentActivities(intent, flags).firstOrNull()
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull()
            } ?: return null
            val activity = info.activityInfo ?: return null
            val label = try { info.loadLabel(pm)?.toString() ?: activity.packageName } catch (_: Throwable) { activity.packageName }
            AppEntry(activity.packageName, activity.name, label)
        } catch (_: Throwable) { null }
    }

    companion object { private const val TAG = "AppDiscovery" }
}
