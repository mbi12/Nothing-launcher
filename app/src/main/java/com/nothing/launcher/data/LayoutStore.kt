package com.nothing.launcher.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.nothing.launcher.model.LauncherLayout
import com.nothing.launcher.model.LayoutJson
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

/** Small in-memory layout with validated, atomic disk writes and backup recovery. */
class LayoutStore(context: Context) {
    private val baseFile = File(context.filesDir, "launcher_layout.json")
    private val backupFile = File(baseFile.path + ".bak")
    private val file = AtomicFile(baseFile)
    private val listeners = CopyOnWriteArrayList<(LauncherLayout) -> Unit>()

    @Volatile var value: LauncherLayout = read()
        private set

    private fun read(): LauncherLayout {
        if (!baseFile.exists() && !backupFile.exists()) return LauncherLayout()
        readCandidate(baseFile)?.let { restored ->
            // A leftover backup must not replace a known-good primary on the next read.
            if (backupFile.exists() && !backupFile.delete()) {
                Log.w(TAG, "Could not remove stale layout backup")
            }
            return restored
        }
        readCandidate(backupFile)?.let { restored ->
            // AtomicFile normally performs this rename in openRead(). Do it only after
            // the backup has parsed successfully; never discard a valid backup for a bad base.
            try {
                if (baseFile.exists() && !baseFile.delete()) {
                    throw IllegalStateException("Could not remove damaged layout")
                }
                file.openRead().close()
            } catch (t: Throwable) {
                // The validated in-memory copy is still safer than the damaged primary.
                Log.w(TAG, "Layout backup could not be promoted", t)
            }
            return restored
        }
        Log.w(TAG, "Layout was missing or invalid; using safe defaults")
        return LauncherLayout()
    }

    private fun readCandidate(candidate: File): LauncherLayout? {
        if (!candidate.isFile) return null
        return try {
            if (candidate.length() > MAX_LAYOUT_BYTES) {
                throw IllegalStateException("Layout exceeds size limit")
            }
            FileInputStream(candidate).use { input ->
                val bytes = input.readBytes()
                if (bytes.size > MAX_LAYOUT_BYTES) throw IllegalStateException("Layout exceeds size limit")
                LayoutJson.parse(String(bytes, StandardCharsets.UTF_8))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Could not read ${candidate.name}", t)
            null
        }
    }

    fun snapshot(): LauncherLayout = value.deepCopy()

    fun addListener(listener: (LauncherLayout) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (LauncherLayout) -> Unit) {
        listeners.remove(listener)
    }

    @Synchronized
    fun update(transform: (LauncherLayout) -> Unit): Boolean {
        val next = value.deepCopy()
        return try {
            transform(next)
            if (next == value) true else commit(next)
        } catch (t: Throwable) {
            Log.e(TAG, "Could not update layout", t)
            false
        }
    }

    @Synchronized
    fun replace(layout: LauncherLayout): Boolean = try {
        if (layout == value) true else commit(layout)
    } catch (t: Throwable) {
        Log.e(TAG, "Could not replace layout", t)
        false
    }

    private fun commit(layout: LauncherLayout): Boolean {
        val validated = try {
            // Round-trip through the schema before touching disk or notifying listeners.
            LayoutJson.fromJson(LayoutJson.toJson(layout))
        } catch (t: Throwable) {
            Log.e(TAG, "Refusing to persist an invalid layout", t)
            return false
        }
        if (!write(validated)) return false
        value = validated
        listeners.forEach { listener ->
            try { listener(value) } catch (t: Throwable) { Log.e(TAG, "Layout listener failed", t) }
        }
        return true
    }

    private fun write(layout: LauncherLayout): Boolean {
        val bytes = try {
            LayoutJson.toJson(layout).toString().toByteArray(StandardCharsets.UTF_8)
        } catch (t: Throwable) {
            Log.e(TAG, "Could not serialize layout", t)
            return false
        }
        if (bytes.size > MAX_LAYOUT_BYTES) {
            Log.e(TAG, "Layout exceeds size limit")
            return false
        }
        var stream: java.io.FileOutputStream? = null
        return try {
            stream = file.startWrite()
            stream.write(bytes)
            stream.fd.sync()
            file.finishWrite(stream)
            true
        } catch (t: Throwable) {
            if (stream != null) try { file.failWrite(stream) } catch (_: Throwable) {}
            Log.e(TAG, "Could not persist layout", t)
            false
        }
    }

    companion object {
        private const val TAG = "LayoutStore"
        internal const val MAX_LAYOUT_BYTES = 1_000_000
    }
}
