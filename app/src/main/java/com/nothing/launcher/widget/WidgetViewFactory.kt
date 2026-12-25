package com.nothing.launcher.widget

import android.content.Context
import android.view.View
import com.nothing.launcher.data.LauncherSettings
import com.nothing.launcher.model.WidgetPlacement
import com.nothing.launcher.model.WidgetType

object WidgetViewFactory {
    fun create(
        context: Context,
        placement: WidgetPlacement,
        settings: LauncherSettings,
        weather: WeatherRepository,
        actions: NothingWidgetView.Actions
    ): View? {
        val type = WidgetType.from(placement.type) ?: return null
        if (type == WidgetType.SYSTEM) return null
        return NothingWidgetView(context, type, settings, weather, actions)
    }
}
