package com.ahmad.lirawidget.util

import android.content.Context
import android.text.format.DateFormat
import com.ahmad.lirawidget.R
import com.ahmad.lirawidget.data.LiraUnit
import com.ahmad.lirawidget.data.MarketData
import com.ahmad.lirawidget.data.RateDirection
import com.ahmad.lirawidget.data.RateType
import com.ahmad.lirawidget.data.UsdQuote
import com.ahmad.lirawidget.data.WidgetConfig
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object RateFormatter {
    private val numberSymbols = DecimalFormatSymbols(Locale.US)

    private fun decimal(pattern: String) = DecimalFormat(pattern, numberSymbols)

    fun quoteValue(quote: UsdQuote, type: RateType): Double = when (type) {
        RateType.BUY -> quote.buy
        RateType.SELL -> quote.sell
        RateType.MID -> (quote.buy + quote.sell) / 2.0
    }

    fun sypPerUsd(quote: UsdQuote, type: RateType, unit: LiraUnit): Double =
        quoteValue(quote, type) * unitMultiplier(unit)

    fun unitMultiplier(unit: LiraUnit): Double = if (unit == LiraUnit.OLD) 100.0 else 1.0

    fun formatSyp(valueInNewLira: Double, unit: LiraUnit): String {
        return if (unit == LiraUnit.OLD) {
            decimal("#,##0").format((valueInNewLira * 100.0).roundToLong())
        } else {
            decimal("#,##0.##").format(valueInNewLira)
        }
    }

    fun formatMainValue(quote: UsdQuote, config: WidgetConfig): String {
        return if (config.direction == RateDirection.USD_TO_SYP) {
            formatSyp(quoteValue(quote, config.rateType), config.liraUnit)
        } else {
            val syp = sypPerUsd(quote, config.rateType, config.liraUnit)
            decimal("0.######").format(1.0 / syp)
        }
    }

    fun formatUsd(value: Double): String {
        val pattern = when {
            abs(value) >= 1.0 -> "#,##0.00"
            abs(value) >= 0.01 -> "0.00##"
            else -> "0.######"
        }
        return "$" + decimal(pattern).format(value)
    }

    fun formatPercent(change: Double): String {
        val arrow = when {
            change > 0.0001 -> "▲"
            change < -0.0001 -> "▼"
            else -> "•"
        }
        return "$arrow ${decimal("0.##").format(abs(change))}%"
    }

    fun rateTypeLabel(context: Context, type: RateType, uppercase: Boolean): String {
        val res = when (type) {
            RateType.BUY -> if (uppercase) R.string.rate_buy_upper else R.string.rate_buy
            RateType.SELL -> if (uppercase) R.string.rate_sell_upper else R.string.rate_sell
            RateType.MID -> if (uppercase) R.string.rate_mid_upper else R.string.rate_mid
        }
        return context.getString(res)
    }

    fun rateLabel(context: Context, config: WidgetConfig): String {
        val type = rateTypeLabel(context, config.rateType, uppercase = true)
        val base = when {
            config.direction == RateDirection.USD_TO_SYP -> context.getString(R.string.one_usd)
            config.liraUnit == LiraUnit.OLD -> context.getString(R.string.one_old_syp)
            else -> context.getString(R.string.one_new_syp)
        }
        return context.getString(R.string.rate_type_line, type, base)
    }

    fun unitSuffix(context: Context, config: WidgetConfig): String {
        if (config.direction == RateDirection.SYP_TO_USD) return "USD"
        return context.getString(
            if (config.liraUnit == LiraUnit.OLD) R.string.syp_old_suffix else R.string.syp_new_suffix,
        )
    }

    fun reverseConversion(context: Context, config: WidgetConfig, quote: UsdQuote): String {
        val syp = sypPerUsd(quote, config.rateType, config.liraUnit)
        return if (config.direction == RateDirection.USD_TO_SYP) {
            context.getString(
                if (config.liraUnit == LiraUnit.OLD) R.string.rev_syp_to_usd_old
                else R.string.rev_syp_to_usd_new,
                formatUsd(1_000.0 / syp),
            )
        } else {
            context.getString(
                if (config.liraUnit == LiraUnit.OLD) R.string.rev_usd_to_syp_old
                else R.string.rev_usd_to_syp_new,
                formatSyp(quoteValue(quote, config.rateType), config.liraUnit),
            )
        }
    }

    fun formatRange(context: Context, low: Double, high: Double, unit: LiraUnit): String =
        context.getString(
            R.string.range_separator,
            formatSyp(low, unit),
            formatSyp(high, unit),
        )

    fun updatedLabel(context: Context, data: MarketData?): String {
        if (data == null) return context.getString(R.string.updating)
        return context.getString(R.string.updated, timeLabel(context, data))
    }

    fun timeLabel(context: Context, data: MarketData): String {
        val instant = data.updatedAt ?: Instant.ofEpochMilli(data.fetchedAt)
        val zone = ZoneId.systemDefault()
        val zoned = instant.atZone(zone)
        val locale = context.resources.configuration.locales.get(0)
        val is24Hour = DateFormat.is24HourFormat(context)
        val timePattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")
        val pattern = if (zoned.toLocalDate() == LocalDate.now(zone)) {
            timePattern
        } else {
            "MMM d, $timePattern"
        }
        return try {
            DateTimeFormatter.ofPattern(pattern, locale).format(zoned)
        } catch (_: Exception) {
            DateTimeFormatter.ofPattern("MMM d, h:mm a", locale).format(zoned)
        }
    }

    fun cityName(context: Context, nameEn: String, nameAr: String): String {
        val arabic = context.resources.configuration.locales.get(0).language == "ar"
        val value = if (arabic) nameAr else nameEn
        return value.ifBlank { nameEn.ifBlank { nameAr } }
    }

    fun isArabic(context: Context): Boolean =
        context.resources.configuration.locales.get(0).language == "ar"
}
