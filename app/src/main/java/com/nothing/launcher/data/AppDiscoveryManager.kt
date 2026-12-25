package com.nothing.launcher.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.nothing.launcher.model.AppEntry
import java.text.Collator
import java.util.Locale

/** Discovers real LAUNCHER activities and refreshes on package add/remove/replace. */
class AppDiscoveryManager(
    private val context: Context,
    private val onChanged: (List<AppEntry>) -> Unit
) {
    private var onError: (Throwable) -> Unit = {}

    /** Secondary overload keeps the original trailing-lambda constructor source-compatible. */
    constructor(
        context: Context,
        onChanged: (List<AppEntry>) -> Unit,
        onError: (Throwable) -> Unit
    ) : this(context, onChanged) {
        this.onError = onError
    }

    private val pm = context.packageManager
    @Volatile var apps: List<AppEntry> = emptyList()
        private set
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.data?.schemeSpecificPart == context?.packageName) return
            refresh(allowEmpty = intent?.action == Intent.ACTION_PACKAGE_REMOVED)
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

    /** Returns false without publishing a partial/empty list when PackageManager fails. */
    @Synchronized
    fun refresh(allowEmpty: Boolean = false): Boolean {
        return try {
            refreshInternal(allowEmpty)
            true
        } catch (t: Throwable) {
            // Keep the last good list on an OEM/package-visibility failure. In particular,
            // do not call HomeScreenManager.reconcile() with this failed snapshot.
            Log.w(TAG, "Package discovery failed; retaining last good list", t)
            try { onError(t) } catch (callbackError: Throwable) { Log.w(TAG, "Discovery error callback failed", callbackError) }
            false
        }
    }

    @Synchronized
    private fun refreshInternal(allowEmpty: Boolean) {
        val found = linkedMapOf<String, AppEntry>()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = query(intent, PackageManager.MATCH_ALL)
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
            val entry = AppEntry(
                packageName = activity.packageName,
                className = activity.name,
                label = label,
                categories = categories,
                updatedAt = packageUpdatedAt(activity.packageName)
            )
            found[entry.id] = entry
        }
        // An unexpected empty result is more likely a visibility/OEM failure than proof
        // that every app was uninstalled. Explicit PACKAGE_REMOVED may authorize empty.
        if (!allowEmpty && found.isEmpty() && apps.isNotEmpty()) {
            throw IllegalStateException("Package query unexpectedly returned no apps")
        }
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        apps = found.values.sortedWith(compareBy(collator) { it.label })
        onChanged(apps)
    }

    fun find(component: String): AppEntry? {
        val parsed = try { ComponentName.unflattenFromString(component) } catch (_: Throwable) { null } ?: return null
        apps.firstOrNull { it.packageName == parsed.packageName && it.className == parsed.className }?.let { return it }
        // Dock defaults may intentionally point to a real non-LAUNCHER system activity.
        return try {
            val info = activityInfo(parsed)
            val label = try { info.loadLabel(pm).toString().ifBlank { parsed.packageName } }
            catch (_: Throwable) { parsed.packageName }
            val launch = intentForComponent(parsed)
            AppEntry(
                packageName = parsed.packageName,
                className = parsed.className,
                label = label,
                updatedAt = packageUpdatedAt(parsed.packageName),
                launchAction = launch?.action ?: Intent.ACTION_MAIN,
                launchData = launch?.dataString
            )
        } catch (_: Throwable) { null }
    }

    fun isInstalled(component: String): Boolean = find(component) != null

    /** True only for a confirmed missing component; transient errors return false. */
    fun isDefinitelyUninstalled(component: String): Boolean {
        val parsed = try { ComponentName.unflattenFromString(component) } catch (_: Throwable) { null } ?: return false
        if (apps.any { it.packageName == parsed.packageName && it.className == parsed.className }) return false
        return try {
            activityInfo(parsed)
            false
        } catch (_: PackageManager.NameNotFoundException) {
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Resolve the preferred/default activity, not an arbitrary first query result. */
    fun resolveIntent(intent: Intent): AppEntry? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            } ?: return null
            val activity = info.activityInfo ?: return null
            val label = try { info.loadLabel(pm)?.toString() ?: activity.packageName } catch (_: Throwable) { activity.packageName }
            AppEntry(
                packageName = activity.packageName,
                className = activity.name,
                label = label,
                updatedAt = packageUpdatedAt(activity.packageName),
                launchAction = intent.action ?: Intent.ACTION_MAIN,
                launchData = intent.dataString
            )
        } catch (_: Throwable) { null }
    }

    private fun intentForComponent(component: ComponentName): Intent? {
        for (intent in defaultDockIntents()) {
            try {
                val match = query(intent, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull { info ->
                    val activity = info.activityInfo
                    activity != null && activity.packageName == component.packageName && activity.name == component.className
                }
                if (match != null) return intent
            } catch (_: Throwable) {
                // Try the next well-known intent; explicit MAIN remains a safe fallback.
            }
        }
        return null
    }

    private fun query(intent: Intent, flags: Int): List<android.content.pm.ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, flags)
        }
    }

    private fun activityInfo(component: ComponentName) = if (Build.VERSION.SDK_INT >= 33) {
        pm.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getActivityInfo(component, 0)
    }

    private fun packageUpdatedAt(packageName: String): Long = try {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(packageName, 0).lastUpdateTime
    } catch (_: Throwable) { 0L }

    companion object {
        private const val TAG = "AppDiscovery"

        /** Intents used only to choose real user/system activities for the initial dock. */
        fun defaultDockIntents(): List<Intent> = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
            Intent(Settings.ACTION_SETTINGS)
        )
    }
}
