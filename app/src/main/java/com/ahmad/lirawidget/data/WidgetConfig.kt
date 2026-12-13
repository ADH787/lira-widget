package com.ahmad.lirawidget.data

import android.content.Context
import org.json.JSONObject

enum class RateType { BUY, SELL, MID }

enum class RateDirection { USD_TO_SYP, SYP_TO_USD }

enum class LiraUnit { NEW, OLD }

enum class WidgetTheme { SYSTEM, DARK, LIGHT, TRANSPARENT }

enum class AccentColor { LAVENDER, GOLD, SKY }

enum class WidgetLayout { DETAILED, MINIMAL }

data class WidgetConfig(
    val appWidgetId: Int,
    val citySlug: String = "damascus",
    val rateType: RateType = RateType.SELL,
    val direction: RateDirection = RateDirection.USD_TO_SYP,
    val liraUnit: LiraUnit = LiraUnit.NEW,
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    val accent: AccentColor = AccentColor.LAVENDER,
    val layout: WidgetLayout = WidgetLayout.DETAILED,
    val showChange: Boolean = true,
    val showReverse: Boolean = false,
    val showBuySell: Boolean = true,
    val refreshMinutes: Int = DEFAULT_REFRESH_MINUTES,
) {
    companion object {
        const val DEFAULT_REFRESH_MINUTES = 30
        val REFRESH_OPTIONS = listOf(15, 30, 60, 180, 360, 0)
    }
}

object WidgetConfigStore {
    private const val PREFS = "lira_widgets"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(appWidgetId: Int) = "widget_$appWidgetId"

    fun exists(context: Context, appWidgetId: Int): Boolean =
        prefs(context).contains(key(appWidgetId))

    fun load(context: Context, appWidgetId: Int): WidgetConfig {
        val raw = prefs(context).getString(key(appWidgetId), null)
            ?: return WidgetConfig(appWidgetId)
        return try {
            val json = JSONObject(raw)
            WidgetConfig(
                appWidgetId = appWidgetId,
                citySlug = json.optString("city", "damascus").ifBlank { "damascus" },
                rateType = json.enumValue("rateType", RateType.SELL),
                direction = json.enumValue("direction", RateDirection.USD_TO_SYP),
                liraUnit = json.enumValue("liraUnit", LiraUnit.NEW),
                theme = json.enumValue("theme", WidgetTheme.SYSTEM),
                accent = json.enumValue("accent", AccentColor.LAVENDER),
                layout = json.enumValue("layout", WidgetLayout.DETAILED),
                showChange = json.optBoolean("showChange", true),
                showReverse = json.optBoolean("showReverse", false),
                showBuySell = json.optBoolean("showBuySell", true),
                refreshMinutes = json.optInt("refreshMinutes", WidgetConfig.DEFAULT_REFRESH_MINUTES)
                    .takeIf { it in WidgetConfig.REFRESH_OPTIONS }
                    ?: WidgetConfig.DEFAULT_REFRESH_MINUTES,
            )
        } catch (_: Exception) {
            WidgetConfig(appWidgetId)
        }
    }

    fun save(context: Context, config: WidgetConfig) {
        val json = JSONObject()
            .put("city", config.citySlug)
            .put("rateType", config.rateType.name)
            .put("direction", config.direction.name)
            .put("liraUnit", config.liraUnit.name)
            .put("theme", config.theme.name)
            .put("accent", config.accent.name)
            .put("layout", config.layout.name)
            .put("showChange", config.showChange)
            .put("showReverse", config.showReverse)
            .put("showBuySell", config.showBuySell)
            .put("refreshMinutes", config.refreshMinutes)
        prefs(context).edit().putString(key(config.appWidgetId), json.toString()).apply()
    }

    fun delete(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(key(appWidgetId)).apply()
    }

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(name: String, fallback: T): T {
        val raw = optString(name, "")
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
