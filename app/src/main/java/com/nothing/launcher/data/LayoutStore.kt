package com.nothing.launcher.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.nothing.launcher.model.LauncherLayout
import com.nothing.launcher.model.LayoutJson
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

/** Small in-memory layout with atomic disk writes; safe after process death/crashes. */
class LayoutStore(context: Context) {
    private val baseFile = File(context.filesDir, "launcher_layout.json")
    private val file = AtomicFile(baseFile)
    private val listeners = CopyOnWriteArrayList<(LauncherLayout) -> Unit>()
    @Volatile var value: LauncherLayout = read()
        private set

    private fun read(): LauncherLayout {
        if (!baseFile.exists() && !File(baseFile.path + ".bak").exists()) return LauncherLayout()
        return try {
            file.openRead().use { input ->
                val text = input.readBytes().toString(StandardCharsets.UTF_8)
                if (text.isBlank()) LauncherLayout() else LayoutJson.parse(text)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Layout could not be read; using safe defaults", t)
            LauncherLayout()
        }
    }

    fun addListener(listener: (LauncherLayout) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (LauncherLayout) -> Unit) {
        listeners.remove(listener)
    }

    @Synchronized
    fun update(transform: (LauncherLayout) -> Unit): LauncherLayout {
        val before = LayoutJson.toJson(value).toString()
        val next = value.deepCopy()
        transform(next)
        if (LayoutJson.toJson(next).toString() == before) return value
        write(next)
        value = next
        listeners.forEach { it(next) }
        return next
    }

    @Synchronized
    fun replace(layout: LauncherLayout) {
        val validated = LayoutJson.fromJson(LayoutJson.toJson(layout))
        write(validated)
        value = validated
        listeners.forEach { it(validated) }
    }

    private fun write(layout: LauncherLayout) {
        var stream: java.io.FileOutputStream? = null
        try {
            stream = file.startWrite()
            stream.write(LayoutJson.toJson(layout).toString().toByteArray(StandardCharsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (t: Throwable) {
            if (stream != null) file.failWrite(stream)
            Log.e(TAG, "Could not persist layout", t)
        }
    }

    companion object { private const val TAG = "LayoutStore" }
}
