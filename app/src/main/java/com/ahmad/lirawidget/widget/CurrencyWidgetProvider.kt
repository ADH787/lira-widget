package com.ahmad.lirawidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.ahmad.lirawidget.data.WidgetConfigStore

open class CurrencyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        WidgetRenderer.updateAll(context)
        WidgetScheduler.sync(context)
        WidgetScheduler.refreshIfStale(context)
    }

    override fun onEnabled(context: Context) {
        WidgetRenderer.updateAll(context)
        WidgetScheduler.sync(context)
        WidgetScheduler.refreshIfStale(context)
    }

    override fun onDisabled(context: Context) {
        WidgetScheduler.sync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetConfigStore.delete(context, it) }
        WidgetScheduler.sync(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        WidgetRenderer.update(context, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val appWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetRenderer.update(context, appWidgetId, refreshing = true)
                WidgetScheduler.refreshNow(context)
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_REFRESH = "com.ahmad.lirawidget.action.REFRESH"
        const val EXTRA_APPWIDGET_ID = "com.ahmad.lirawidget.extra.APPWIDGET_ID"
    }
}
