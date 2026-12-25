package com.nothing.launcher.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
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

    fun startListening() = host.startListening()
    fun stopListening() = host.stopListening()

    fun view(placement: WidgetPlacement): View {
        val id = placement.appWidgetId
        val info = if (id == null) null else try { manager.getAppWidgetInfo(id) } catch (_: Throwable) { null }
        if (id == null || info == null) {
            return TextView(appContext).apply {
                text = "WIDGET UNAVAILABLE"
                setTextColor(Color.GRAY)
                textSize = 11f
                gravity = Gravity.CENTER
                minHeight = (120 * resources.displayMetrics.density).toInt()
            }
        }
        return try {
            host.createView(appContext, id, info).apply {
                contentDescription = "System widget"
            }
        } catch (_: Throwable) {
            TextView(appContext).apply {
                text = "WIDGET COULD NOT LOAD"
                setTextColor(Color.GRAY)
                gravity = Gravity.CENTER
                minHeight = (120 * resources.displayMetrics.density).toInt()
            }
        }
    }

    fun delete(id: Int) {
        try { host.deleteAppWidgetId(id) } catch (_: Throwable) {}
    }

    fun info(id: Int) = try { manager.getAppWidgetInfo(id) } catch (_: Throwable) { null }
    fun manager(): AppWidgetManager = manager

    companion object { const val HOST_ID = 0x4E4F5448 }
}
