package com.nothing.launcher.icon

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

/** Discovers standard ADW/GO-compatible packs and Nothing Launcher packs. */
class IconPackManager(private val context: Context) {
    private val pm = context.packageManager

    data class PackInfo(val packageName: String, val label: String)
    data class IconPack(val packageName: String, val label: String, val entries: Map<String, String>)

    fun discover(): List<PackInfo> {
        val found = linkedMapOf<String, PackInfo>()
        ACTIONS.forEach { action ->
            try {
                val result = query(Intent(action))
                result.forEach { info ->
                    val activity = info.activityInfo ?: return@forEach
                    if (activity.packageName == context.packageName) return@forEach
                    val label = try { info.loadLabel(pm).toString() } catch (_: Throwable) { activity.packageName }
                    found[activity.packageName] = PackInfo(activity.packageName, label)
                }
            } catch (_: Throwable) {
                // One unavailable pack query must not hide packs found through other actions.
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun load(info: PackInfo): IconPack? {
        val entries = mutableMapOf<String, String>()
        return try {
            val packContext = context.createPackageContext(info.packageName, Context.CONTEXT_IGNORE_SECURITY)
            packContext.assets.open("appfilter.xml").use { stream ->
                val parser = Xml.newPullParser()
                parser.setInput(stream, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val drawable = parser.getAttributeValue(null, "drawable")
                        val rawComponent = parser.getAttributeValue(null, "component")
                        val rawPackage = parser.getAttributeValue(null, "package")
                        if (!drawable.isNullOrBlank()) {
                            if (!rawPackage.isNullOrBlank()) entries[rawPackage] = drawable
                            normalizeComponent(rawComponent)?.let { entries[it] = drawable }
                        }
                    }
                    event = parser.next()
                }
            }
            IconPack(info.packageName, info.label, entries)
        } catch (_: Throwable) {
            // A pack without appfilter.xml can still expose a single package drawable.
            IconPack(info.packageName, info.label, entries)
        }
    }

    private fun query(intent: Intent) = if (Build.VERSION.SDK_INT >= 33) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
    }

    private fun normalizeComponent(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.removePrefix("ComponentInfo{").removeSuffix("}")
        return try { ComponentName.unflattenFromString(cleaned)?.flattenToString() } catch (_: Throwable) { null }
    }

    companion object {
        val ACTIONS = listOf(
            "com.nothing.launcher.ICON_PACK",
            "org.adw.launcher.THEMES",
            "com.gau.go.launcherex.THEMES",
            "com.novalauncher.THEME"
        )
    }
}
