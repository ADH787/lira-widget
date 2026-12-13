package com.ahmad.lirawidget.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

object WidgetProviders {
    fun components(context: Context): List<ComponentName> = listOf(
        ComponentName(context.applicationContext, CurrencyWidgetProvider::class.java),
        ComponentName(context.applicationContext, CompactCurrencyWidgetProvider::class.java),
    )

    fun ids(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context.applicationContext)
        return components(context)
            .flatMap { manager.getAppWidgetIds(it).toList() }
            .distinct()
            .toIntArray()
    }
}
