package com.nothing.launcher.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.TextView
import com.nothing.launcher.model.WidgetPlacement

/** Owns AppWidgetHost IDs and creates real hosted views; failures become placeholders. */
class SystemWidgetController(context: Context) {
    private val appContext = context.applicationContext
    private val manager = AppWidgetManager.getInstance(appContext)
    val host = object : AppWidgetHost(appContext, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: android.appwidget.AppWidgetProviderInfo): AppWidgetHostView {
            return super.onCreateView(context, appWidgetId, appWidget)
        }
    }

    fun allocate(): Int = try {
        host.allocateAppWidgetId()
    } catch (error: Throwable) {
        Log.w(TAG, "Could not allocate app widget ID", error)
        AppWidgetManager.INVALID_APPWIDGET_ID
    }

    fun startListening() = try { host.startListening() } catch (error: Throwable) {
        Log.w(TAG, "Widget host could not start listening", error)
    }

    fun stopListening() = try { host.stopListening() } catch (error: Throwable) {
        Log.w(TAG, "Widget host could not stop listening", error)
    }

    fun view(placement: WidgetPlacement): View {
        val id = placement.appWidgetId
        val expectedProvider = try { placement.provider?.let { ComponentName.unflattenFromString(it) } }
        catch (_: Throwable) { null }
        val info = if (id == null || id == AppWidgetManager.INVALID_APPWIDGET_ID) null
        else try { manager.getAppWidgetInfo(id) } catch (_: Throwable) { null }
        if (id == null || info == null || expectedProvider == null || info.provider != expectedProvider) {
            return placeholder("WIDGET UNAVAILABLE")
        }
        return try {
            host.createView(appContext, id, info).apply {
                contentDescription = "System widget"
            }
        } catch (error: Throwable) {
            Log.w(TAG, "Widget view could not be created", error)
            placeholder("WIDGET COULD NOT LOAD")
        }
    }

    fun delete(id: Int) {
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        try { host.deleteAppWidgetId(id) } catch (error: Throwable) {
            Log.w(TAG, "Could not delete app widget ID", error)
        }
    }

    fun info(id: Int) = if (id == AppWidgetManager.INVALID_APPWIDGET_ID) null
    else try { manager.getAppWidgetInfo(id) } catch (_: Throwable) { null }

    fun manager(): AppWidgetManager = manager

    private fun placeholder(message: String): TextView = TextView(appContext).apply {
        text = message
        contentDescription = message
        setTextColor(Color.GRAY)
        textSize = 11f
        gravity = Gravity.CENTER
        minHeight = (120 * resources.displayMetrics.density).toInt()
    }

    companion object {
        private const val TAG = "SystemWidgets"
        // Stable across process death so Android can find this host's allocated IDs.
        const val HOST_ID = 0x4E4F5448
    }
}
