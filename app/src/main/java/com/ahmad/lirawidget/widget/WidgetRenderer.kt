package com.ahmad.lirawidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.ahmad.lirawidget.R
import com.ahmad.lirawidget.data.LiraUnit
import com.ahmad.lirawidget.data.MarketData
import com.ahmad.lirawidget.data.RateDirection
import com.ahmad.lirawidget.data.RateRepository
import com.ahmad.lirawidget.data.RateType
import com.ahmad.lirawidget.data.UsdQuote
import com.ahmad.lirawidget.data.WidgetConfig
import com.ahmad.lirawidget.data.WidgetConfigStore
import com.ahmad.lirawidget.data.WidgetLayout
import com.ahmad.lirawidget.ui.CompactWidgetConfigActivity
import com.ahmad.lirawidget.ui.WidgetConfigActivity
import com.ahmad.lirawidget.ui.WidgetPalette
import com.ahmad.lirawidget.ui.WidgetStyle
import com.ahmad.lirawidget.util.RateFormatter
import androidx.core.net.toUri
import kotlin.math.max

object WidgetRenderer {
    fun update(context: Context, appWidgetId: Int, refreshing: Boolean = false) {
        val manager = AppWidgetManager.getInstance(context)
        runCatching {
            val config = WidgetConfigStore.load(context, appWidgetId)
            val remoteViews = build(context, manager, appWidgetId, config, refreshing)
            manager.updateAppWidget(appWidgetId, remoteViews)
        }
    }

    fun updateAll(context: Context, refreshing: Boolean = false) {
        WidgetProviders.ids(context).forEach { id ->
            update(context, id, refreshing)
        }
    }

    private fun build(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        config: WidgetConfig,
        refreshing: Boolean,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_lira)
        val palette = WidgetStyle.palette(context, config.theme, config.accent)
        val data = RateRepository.cached(context)
        val city = data?.city(config.citySlug) ?: data?.fallbackCity()
        val quote = city?.let { data?.quotes?.get(it.slug) } ?: data?.quote(config.citySlug)

        val options = manager.getAppWidgetOptions(appWidgetId)
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            .takeIf { it > 0 } ?: 250
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            .takeIf { it > 0 } ?: 160

        val aspect = if (heightDp > 0) widthDp.toFloat() / heightDp else 1f
        val useMinimal = config.layout == WidgetLayout.MINIMAL ||
            widthDp < 200 ||
            heightDp < 136 ||
            aspect >= 2.3f
        if (useMinimal) {
            return buildMinimal(context, appWidgetId, config, palette, quote, widthDp, heightDp)
        }

        val showHeader = heightDp >= 150
        val showLiveText = showHeader && widthDp >= 228
        val showCity = showHeader && widthDp >= 216
        val showChange = config.showChange && quote != null && heightDp >= 170
        val showQuotes = config.showBuySell && quote != null && heightDp >= 198 && widthDp >= 268
        val showReverse = config.showReverse && quote != null &&
            if (showQuotes) heightDp >= 260 else heightDp >= 200
        val showBrand = widthDp >= 286
        val showUpdated = widthDp >= 176

        applyPalette(rv, palette)
        applyPadding(rv, context, widthDp, heightDp)

        rv.setViewVisibility(R.id.header_row, visible(showHeader))
        rv.setViewVisibility(R.id.live_text, visible(showLiveText))
        rv.setViewVisibility(R.id.city_text, visible(showCity))
        rv.setViewVisibility(R.id.change_text, visible(showChange))
        rv.setViewVisibility(R.id.reverse_text, visible(showReverse))
        rv.setViewVisibility(R.id.quotes_row, visible(showQuotes))
        rv.setViewVisibility(R.id.brand_text, visible(showBrand))
        rv.setViewVisibility(R.id.updated_text, visible(showUpdated))

        val mainValue = quote?.let { RateFormatter.formatMainValue(it, config) } ?: "—"
        val rateSize = rateTextSize(mainValue, widthDp, heightDp)
        rv.setTextViewTextSize(R.id.rate_value, TypedValue.COMPLEX_UNIT_SP, rateSize)

        val pairText = context.getString(
            if (config.direction == RateDirection.USD_TO_SYP) {
                R.string.widget_pair
            } else {
                R.string.widget_pair_reverse
            },
        )
        val cityName = city?.let { RateFormatter.cityName(context, it.nameEn, it.nameAr) }
            ?: context.getString(R.string.city_general)
        val typeLabel = RateFormatter.rateTypeLabel(context, config.rateType, uppercase = true)
        val baseLabel = context.getString(
            when {
                config.direction == RateDirection.USD_TO_SYP -> R.string.one_usd
                config.liraUnit == LiraUnit.OLD -> R.string.one_old_syp
                else -> R.string.one_new_syp
            },
        )

        rv.setTextViewText(R.id.pair_text, pairText)
        rv.setTextViewText(R.id.city_text, cityName)
        rv.setTextViewText(R.id.rate_badge, typeLabel)
        rv.setTextViewText(R.id.rate_base, baseLabel)
        rv.setTextViewText(R.id.rate_value, mainValue)
        rv.setTextViewText(R.id.rate_unit, RateFormatter.unitSuffix(context, config))
        rv.setTextViewText(R.id.buy_label, context.getString(R.string.rate_buy_upper))
        rv.setTextViewText(R.id.sell_label, context.getString(R.string.rate_sell_upper))
        rv.setImageViewResource(R.id.refresh_button, palette.refreshIcon)
        rv.setImageViewResource(R.id.settings_button, palette.settingsIcon)
        rv.setContentDescription(R.id.refresh_button, context.getString(R.string.cd_refresh))
        rv.setContentDescription(R.id.settings_button, context.getString(R.string.cd_settings))
        rv.setContentDescription(R.id.widget_root, context.getString(R.string.cd_widget))

        val lastFailed = RateRepository.lastRefreshFailed(context)
        val stale = quote != null && isStale(context, data, config)

        if (quote != null && data != null) {
            bindQuote(rv, context, config, quote, palette, showChange, showQuotes)
        } else {
            rv.setTextViewText(R.id.buy_value, "—")
            rv.setTextViewText(R.id.sell_value, "—")
        }

        if (quote != null && showReverse) {
            rv.setTextViewText(
                R.id.reverse_text,
                RateFormatter.reverseConversion(context, config, quote),
            )
        }

        val liveText = when {
            refreshing -> context.getString(R.string.widget_loading)
            quote == null && lastFailed -> context.getString(R.string.widget_cached)
            quote == null -> context.getString(R.string.widget_loading)
            lastFailed || stale -> context.getString(R.string.widget_cached)
            else -> context.getString(R.string.widget_live)
        }
        val liveColor = when {
            refreshing -> palette.secondary
            quote == null && lastFailed -> palette.warning
            quote == null -> palette.secondary
            lastFailed || stale -> palette.warning
            else -> palette.accent
        }
        rv.setTextViewText(R.id.live_dot, "●")
        rv.setTextViewText(R.id.live_text, liveText)
        rv.setTextColor(R.id.live_dot, liveColor)
        rv.setTextColor(R.id.live_text, liveColor)

        val updated = when {
            refreshing -> context.getString(R.string.updating) to palette.accent
            data == null && !RateRepository.hasApiKey() ->
                context.getString(R.string.no_api_key) to palette.warning
            data == null && lastFailed ->
                context.getString(R.string.rates_unavailable) to palette.warning
            data == null -> context.getString(R.string.updating) to palette.accent
            lastFailed -> context.getString(
                R.string.offline,
                RateFormatter.timeLabel(context, data),
            ) to palette.warning
            else -> RateFormatter.updatedLabel(context, data) to palette.secondary
        }
        rv.setTextViewText(R.id.updated_text, updated.first)
        rv.setTextColor(R.id.updated_text, updated.second)

        rv.setOnClickPendingIntent(R.id.refresh_button, refreshPendingIntent(context, appWidgetId))
        rv.setOnClickPendingIntent(R.id.settings_button, settingsPendingIntent(context, appWidgetId))
        rv.setOnClickPendingIntent(R.id.widget_root, settingsPendingIntent(context, appWidgetId))

        return rv
    }

    private fun buildMinimal(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        palette: WidgetPalette,
        quote: UsdQuote?,
        widthDp: Int,
        heightDp: Int,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_lira_minimal)
        val value = quote?.let { RateFormatter.formatMainValue(it, config) } ?: "—"
        val unit = RateFormatter.unitSuffix(context, config)

        rv.setInt(R.id.widget_root, "setBackgroundResource", palette.rootBackground)
        rv.setTextColor(R.id.pair_text, palette.secondary)
        rv.setTextColor(R.id.rate_value, palette.primary)
        rv.setTextColor(R.id.rate_unit, palette.secondary)
        rv.setTextViewText(
            R.id.pair_text,
            context.getString(
                if (config.direction == RateDirection.USD_TO_SYP) {
                    R.string.widget_pair_compact
                } else {
                    R.string.widget_pair_reverse_compact
                },
            ),
        )
        rv.setTextViewText(R.id.rate_value, value)
        rv.setTextViewText(R.id.rate_unit, unit)

        // At 2x2 and other tiny widths, the unit is dropped so the rate can
        // stay large and readable. The USD/SYP corner label keeps the context.
        val showUnit = widthDp >= 200
        rv.setViewVisibility(R.id.rate_unit, if (showUnit) View.VISIBLE else View.GONE)
        val availableWidth = (widthDp - 32 - if (showUnit) 60 else 0).coerceAtLeast(36)
        val byWidth = availableWidth / (value.length.coerceAtLeast(1) * 0.6f)
        val byHeight = (heightDp - 32).coerceAtLeast(30) * 0.85f
        val textSize = minOf(byWidth, byHeight).coerceIn(20f, 104f)
        rv.setTextViewTextSize(R.id.rate_value, TypedValue.COMPLEX_UNIT_SP, textSize)

        rv.setOnClickPendingIntent(R.id.widget_root, settingsPendingIntent(context, appWidgetId))
        rv.setContentDescription(R.id.widget_root, context.getString(R.string.cd_widget))
        return rv
    }

    private fun bindQuote(
        rv: RemoteViews,
        context: Context,
        config: WidgetConfig,
        quote: UsdQuote,
        palette: WidgetPalette,
        showChange: Boolean,
        showQuotes: Boolean,
    ) {
        rv.setTextViewText(R.id.buy_value, RateFormatter.formatSyp(quote.buy, config.liraUnit))
        rv.setTextViewText(R.id.sell_value, RateFormatter.formatSyp(quote.sell, config.liraUnit))

        val buySelected = config.rateType == RateType.BUY
        val sellSelected = config.rateType == RateType.SELL
        rv.setInt(
            R.id.buy_card,
            "setBackgroundResource",
            if (buySelected) palette.selectedBackground else palette.surfaceBackground,
        )
        rv.setInt(
            R.id.sell_card,
            "setBackgroundResource",
            if (sellSelected) palette.selectedBackground else palette.surfaceBackground,
        )
        rv.setTextColor(R.id.buy_label, if (buySelected) palette.onAccent else palette.secondary)
        rv.setTextColor(R.id.buy_value, if (buySelected) palette.onAccent else palette.primary)
        rv.setTextColor(R.id.sell_label, if (sellSelected) palette.onAccent else palette.secondary)
        rv.setTextColor(R.id.sell_value, if (sellSelected) palette.onAccent else palette.primary)

        if (showChange) {
            rv.setTextViewText(
                R.id.change_text,
                context.getString(
                    R.string.change_today,
                    RateFormatter.formatPercent(quote.change),
                ),
            )
            val changeColor = when {
                quote.change > 0.0001 -> palette.positive
                quote.change < -0.0001 -> palette.negative
                else -> palette.neutral
            }
            rv.setTextColor(R.id.change_text, changeColor)
        }

        if (!showQuotes) {
            // Keep the hidden cards consistent with the selected accent.
            rv.setTextColor(R.id.buy_label, palette.secondary)
            rv.setTextColor(R.id.buy_value, palette.primary)
            rv.setTextColor(R.id.sell_label, palette.secondary)
            rv.setTextColor(R.id.sell_value, palette.primary)
        }
    }

    private fun applyPalette(rv: RemoteViews, palette: WidgetPalette) {
        rv.setInt(R.id.widget_root, "setBackgroundResource", palette.rootBackground)
        rv.setInt(R.id.rate_badge, "setBackgroundResource", palette.selectedBackground)
        rv.setTextColor(R.id.rate_badge, palette.onAccent)
        rv.setTextColor(R.id.pair_text, palette.secondary)
        rv.setTextColor(R.id.city_text, palette.secondary)
        rv.setTextColor(R.id.rate_base, palette.secondary)
        rv.setTextColor(R.id.rate_value, palette.primary)
        rv.setTextColor(R.id.rate_unit, palette.secondary)
        rv.setTextColor(R.id.reverse_text, palette.secondary)
        rv.setTextColor(R.id.buy_label, palette.secondary)
        rv.setTextColor(R.id.buy_value, palette.primary)
        rv.setTextColor(R.id.sell_label, palette.secondary)
        rv.setTextColor(R.id.sell_value, palette.primary)
        rv.setTextColor(R.id.updated_text, palette.secondary)
        rv.setTextColor(R.id.brand_text, palette.secondary)
        rv.setInt(R.id.buy_card, "setBackgroundResource", palette.surfaceBackground)
        rv.setInt(R.id.sell_card, "setBackgroundResource", palette.surfaceBackground)
    }

    private fun applyPadding(
        rv: RemoteViews,
        context: Context,
        widthDp: Int,
        heightDp: Int,
    ) {
        val density = context.resources.displayMetrics.density
        val compact = widthDp < 230 || heightDp < 190
        val horizontal = ((if (compact) 14 else 18) * density).toInt()
        val top = ((if (compact) 10 else 12) * density).toInt()
        val bottom = ((if (compact) 8 else 10) * density).toInt()
        rv.setViewPadding(R.id.widget_root, horizontal, top, horizontal, bottom)
    }

    private fun rateTextSize(value: String, widthDp: Int, heightDp: Int): Float = when {
        value.length >= 8 -> 30f
        widthDp < 200 -> 28f
        widthDp < 235 -> 34f
        heightDp >= 228 -> 46f
        heightDp < 166 -> 38f
        else -> 42f
    }

    private fun isStale(context: Context, data: MarketData?, config: WidgetConfig): Boolean {
        if (data == null) return true
        val intervalMinutes = if (config.refreshMinutes > 0) config.refreshMinutes else 360
        val maxAgeMs = max(3 * 60 * 60 * 1000L, intervalMinutes * 3L * 60L * 1000L)
        return System.currentTimeMillis() - data.fetchedAt > maxAgeMs
    }

    private fun visible(show: Boolean): Int = if (show) View.VISIBLE else View.GONE

    private fun refreshPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, CurrencyWidgetProvider::class.java).apply {
            action = CurrencyWidgetProvider.ACTION_REFRESH
            data = "lira://refresh/$appWidgetId".toUri()
            putExtra(CurrencyWidgetProvider.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun settingsPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)
        val compact = info?.provider ==
            ComponentName(context, CompactCurrencyWidgetProvider::class.java)
        val activity = if (compact) CompactWidgetConfigActivity::class.java else WidgetConfigActivity::class.java
        val intent = Intent(context, activity).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            data = "lira://configure/$appWidgetId".toUri()
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId + 100_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
