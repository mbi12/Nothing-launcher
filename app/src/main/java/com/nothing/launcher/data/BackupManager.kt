package com.nothing.launcher.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import com.nothing.launcher.model.LayoutJson
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** SAF-based, schema-validated backup containing both settings and home layout. */
object BackupManager {
    private const val SCHEMA = 1
    private const val MAX_BACKUP_BYTES = 2_000_000
    private const val TAG = "BackupManager"

    suspend fun export(context: Context, uri: Uri, settingsStore: SettingsStore, layoutStore: LayoutStore): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val settings = settingsStore.settings.first()
                val root = JSONObject()
                    .put("schema", SCHEMA)
                    .put("settings", settingsToJson(settings))
                    .put("layout", LayoutJson.toJson(layoutStore.snapshot()))
                val bytes = root.toString().toByteArray(StandardCharsets.UTF_8)
                require(bytes.size in 1..MAX_BACKUP_BYTES) { "Backup is too large" }
                // Validate the exact bytes before opening/truncating the destination.
                val check = JSONObject(String(bytes, StandardCharsets.UTF_8))
                settingsFromJson(check.getJSONObject("settings"))
                LayoutJson.fromJson(check.getJSONObject("layout"))
                writeDestination(context, uri, bytes)
            } catch (error: Throwable) {
                Log.w(TAG, "Backup export failed", error)
                false
            }
        }

    suspend fun restore(context: Context, uri: Uri, settingsStore: SettingsStore, layoutStore: LayoutStore): Boolean {
        val bytes = withContext(Dispatchers.IO) {
            try { readBytes(context, uri) } catch (error: Throwable) {
                Log.w(TAG, "Backup could not be read", error)
                null
            }
        } ?: return false
        return try {
            require(bytes.size in 1..MAX_BACKUP_BYTES) { "Backup is empty or too large" }
            val root = JSONObject(String(bytes, StandardCharsets.UTF_8))
            require(root.getInt("schema") == SCHEMA) { "Unsupported backup schema" }
            // Parse everything before changing either persistent store.
            val restoredSettings = settingsFromJson(root.getJSONObject("settings"))
            val restoredLayout = LayoutJson.fromJson(root.getJSONObject("layout"))
            val previousSettings = settingsStore.settings.first()
            val previousLayout = layoutStore.snapshot()
            if (!layoutStore.replace(restoredLayout)) return false
            if (settingsStore.update { restoredSettings }) {
                true
            } else {
                if (!layoutStore.replace(previousLayout)) {
                    Log.e(TAG, "Layout rollback after failed settings restore also failed")
                }
                false
            }
        } catch (error: Throwable) {
            Log.w(TAG, "Backup restore rejected", error)
            false
        }
    }

    /** File URIs get a real atomic replace. SAF providers only offer a verified, rollback-best-effort write. */
    private fun writeDestination(context: Context, uri: Uri, bytes: ByteArray): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            val atomic = AtomicFile(File(path))
            var stream: FileOutputStream? = null
            return try {
                stream = atomic.startWrite()
                stream.write(bytes)
                stream.fd.sync()
                atomic.finishWrite(stream)
                true
            } catch (error: Throwable) {
                if (stream != null) try { atomic.failWrite(stream) } catch (_: Throwable) {}
                Log.w(TAG, "Atomic backup write failed", error)
                false
            }
        }

        val previous = try { readBytes(context, uri) } catch (_: Throwable) { null }
        val temporary = File.createTempFile("nothing-backup-", ".json", context.cacheDir)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            writeContent(context, uri, temporary.readBytes())
            val written = readBytes(context, uri)
            if (written == null || !written.contentEquals(bytes)) {
                throw IllegalStateException("Backup verification failed")
            }
            return true
        } catch (error: Throwable) {
            Log.w(TAG, "Backup content write failed", error)
            if (previous != null) {
                try { writeContent(context, uri, previous) } catch (rollback: Throwable) {
                    Log.e(TAG, "Could not roll back destination backup", rollback)
                }
            }
            return false
        } finally {
            if (!temporary.delete()) Log.w(TAG, "Could not delete temporary backup")
        }
    }

    private fun writeContent(context: Context, uri: Uri, bytes: ByteArray) {
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("Destination is not writable")
        stream.use { output ->
            output.write(bytes)
            output.flush()
            if (output is FileOutputStream) output.fd.sync()
        }
    }

    private fun readBytes(context: Context, uri: Uri): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        return input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_BACKUP_BYTES) throw IllegalStateException("Backup exceeds size limit")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    internal fun settingsToJson(s: LauncherSettings) = JSONObject()
        .put("iconSizeDp", s.iconSizeDp)
        .put("homeColumns", s.homeColumns)
        .put("homeRows", s.homeRows)
        .put("drawerColumns", s.drawerColumns)
        .put("dockCount", s.dockCount)
        .put("dockLabels", s.dockLabels)
        .put("clock24Hour", s.clock24Hour)
        .put("clockStyle", s.clockStyle)
        .put("iconStyle", s.iconStyle)
        .put("homeLabels", s.homeLabels)
        .put("showHomeClock", s.showHomeClock)
        .put("dateFormat", s.dateFormat)
        .put("font", s.font)
        .put("darkTheme", s.darkTheme)
        .put("wallpaper", s.wallpaper)
        .put("wallpaperUri", s.wallpaperUri ?: JSONObject.NULL)
        .put("drawerSort", s.drawerSort)
        .put("animationSpeed", s.animationSpeed)
        .put("swipeUp", s.swipeUp)
        .put("swipeDown", s.swipeDown)
        .put("doubleTapLock", s.doubleTapLock)
        .put("doubleTapApp", s.doubleTapApp)
        .put("doubleTapComponent", s.doubleTapComponent ?: JSONObject.NULL)
        .put("pinchEdit", s.pinchEdit)
        .put("hiddenPackages", JSONArray(s.hiddenPackages))
        .put("iconPack", s.iconPack)
        .put("showWeather", s.showWeather)
        .put("onboardingComplete", s.onboardingComplete)

    internal fun settingsFromJson(j: JSONObject): LauncherSettings {
        val hidden = mutableSetOf<String>()
        val hiddenJson = j.getJSONArray("hiddenPackages")
        for (i in 0 until hiddenJson.length()) {
            val packageName = hiddenJson.getString(i)
            require(packageName.isNotBlank() && hidden.add(packageName)) { "Invalid hidden package list" }
        }
        val wallpaper = j.getString("wallpaper")
        require(wallpaper in setOf("stock", "plain", "dots", "grid", "system", "custom")) { "Invalid wallpaper" }
        val font = j.getString("font")
        require(font in setOf("doto", "system")) { "Invalid font" }
        val clockStyle = if (j.has("clockStyle")) j.getString("clockStyle") else "analog"
        require(clockStyle in setOf("analog", "solid", "dots")) { "Invalid clock style" }
        val iconStyle = if (j.has("iconStyle")) j.getString("iconStyle") else "original"
        require(iconStyle in setOf("original", "monochrome")) { "Invalid icon style" }
        val homeLabels = if (j.has("homeLabels")) j.getBoolean("homeLabels") else true
        val showHomeClock = if (j.has("showHomeClock")) j.getBoolean("showHomeClock") else true
        val dateFormat = j.getString("dateFormat")
        require(dateFormat.isNotBlank() && dateFormat.length <= 64) { "Invalid date format" }
        try { SimpleDateFormat(dateFormat, Locale.US) } catch (error: Throwable) {
            throw IllegalArgumentException("Invalid date format", error)
        }
        val wallpaperUri = if (j.isNull("wallpaperUri")) null else j.getString("wallpaperUri")
        require(wallpaper != "custom" || !wallpaperUri.isNullOrBlank()) { "Custom wallpaper needs a URI" }
        val doubleTapComponent = if (j.isNull("doubleTapComponent")) null else j.getString("doubleTapComponent")
        require(doubleTapComponent == null || LayoutJson.isValidComponent(doubleTapComponent)) { "Invalid gesture component" }
        return LauncherSettings(
            iconSizeDp = boundedInt(j, "iconSizeDp", 40, 80),
            homeColumns = boundedInt(j, "homeColumns", 3, 6),
            homeRows = boundedInt(j, "homeRows", 3, 6),
            drawerColumns = boundedInt(j, "drawerColumns", 3, 6),
            dockCount = boundedInt(j, "dockCount", 4, 5),
            dockLabels = j.getBoolean("dockLabels"),
            clock24Hour = j.getBoolean("clock24Hour"),
            dateFormat = dateFormat,
            font = font,
            darkTheme = j.getBoolean("darkTheme"),
            wallpaper = wallpaper,
            wallpaperUri = wallpaperUri,
            drawerSort = j.getBoolean("drawerSort"),
            animationSpeed = boundedInt(j, "animationSpeed", 0, 2),
            swipeUp = j.getBoolean("swipeUp"),
            swipeDown = j.getBoolean("swipeDown"),
            doubleTapLock = j.getBoolean("doubleTapLock"),
            doubleTapApp = j.getBoolean("doubleTapApp"),
            doubleTapComponent = doubleTapComponent,
            pinchEdit = j.getBoolean("pinchEdit"),
            hiddenPackages = hidden,
            iconPack = j.getString("iconPack"),
            showWeather = j.getBoolean("showWeather"),
            onboardingComplete = j.getBoolean("onboardingComplete"),
            clockStyle = clockStyle,
            iconStyle = iconStyle,
            homeLabels = homeLabels,
            showHomeClock = showHomeClock
        )
    }

    private fun boundedInt(json: JSONObject, key: String, min: Int, max: Int): Int {
        val value = json.getInt(key)
        require(value in min..max) { "Invalid $key" }
        return value
    }
}
