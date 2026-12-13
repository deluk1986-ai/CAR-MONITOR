package ru.carmonitor.obd

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class MonitorWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_monitor)
            views.setTextViewText(R.id.status, "OPEN APP")
            manager.updateAppWidget(id, views)
        }
    }
}
