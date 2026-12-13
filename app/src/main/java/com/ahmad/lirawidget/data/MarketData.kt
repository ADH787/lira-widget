package com.ahmad.lirawidget.data

import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

data class City(
    val slug: String,
    val nameEn: String,
    val nameAr: String,
) {
    fun name(arabic: Boolean): String {
        val localized = if (arabic) nameAr else nameEn
        return localized.ifBlank { nameEn.ifBlank { slug } }
    }
}

data class UsdQuote(
    val buy: Double,
    val sell: Double,
    val change: Double,
    val previousClose: Double,
    val dayLow: Double,
    val dayHigh: Double,
    val changeWeek: Double,
    val changeMonth: Double,
    val changeYear: Double,
)

data class MarketData(
    val cities: List<City>,
    val quotes: Map<String, UsdQuote>,
    val updatedAt: Instant?,
    val fetchedAt: Long,
) {
    fun city(slug: String): City? = cities.firstOrNull { it.slug == slug }

    fun fallbackCity(): City? = cities.firstOrNull()

    fun quote(slug: String): UsdQuote? =
        quotes[slug] ?: fallbackCity()?.let { quotes[it.slug] } ?: quotes.values.firstOrNull()

    companion object {
        fun parse(raw: String, fetchedAt: Long): MarketData {
            val root = JSONObject(raw)
            if (!root.optBoolean("ok", false)) {
                throw IllegalArgumentException("API returned an unsuccessful response")
            }
            val data = root.getJSONObject("data")

            val cities = mutableListOf<City>()
            val cityArray = data.optJSONArray("cities") ?: throw IllegalArgumentException("Missing cities")
            for (i in 0 until cityArray.length()) {
                val item = cityArray.optJSONObject(i) ?: continue
                val slug = item.optString("slug")
                if (slug.isBlank()) continue
                cities += City(
                    slug = slug,
                    nameEn = item.optString("name_en").ifBlank { slug },
                    nameAr = item.optString("name_ar"),
                )
            }

            val currencies = data.optJSONArray("currencies")
                ?: throw IllegalArgumentException("Missing currencies")
            var usd: JSONObject? = null
            for (i in 0 until currencies.length()) {
                val currency = currencies.optJSONObject(i) ?: continue
                if (currency.optString("code") == "USD") {
                    usd = currency
                    break
                }
            }
            val usdObject = usd ?: throw IllegalArgumentException("USD rate missing")

            // The widget always requests the new-lira feed. If the endpoint ever
            // returns the old feed instead, normalize it to new lira here.
            val sourceUnit = data.optString("unit", "new")
            val scale = if (sourceUnit == "old") 0.01 else 1.0

            val quoteMap = mutableMapOf<String, UsdQuote>()
            val quoteCities = usdObject.optJSONObject("cities") ?: JSONObject()
            val keys = quoteCities.keys()
            while (keys.hasNext()) {
                val slug = keys.next()
                val item = quoteCities.optJSONObject(slug) ?: continue
                val buy = item.optDouble("buy", 0.0) * scale
                val sell = item.optDouble("sell", 0.0) * scale
                if (buy <= 0.0 || sell <= 0.0) continue
                quoteMap[slug] = UsdQuote(
                    buy = buy,
                    sell = sell,
                    change = item.optDouble("change", 0.0),
                    previousClose = item.optDouble("prev_close", buy) * scale,
                    dayLow = item.optDouble("day_low", buy) * scale,
                    dayHigh = item.optDouble("day_high", sell) * scale,
                    changeWeek = item.optDouble("change_week", 0.0),
                    changeMonth = item.optDouble("change_month", 0.0),
                    changeYear = item.optDouble("change_year", 0.0),
                )
            }
            if (quoteMap.isEmpty()) throw IllegalArgumentException("No usable USD quotes")

            val updatedAt = data.optString("updated_at").takeIf { it.isNotBlank() }?.let {
                runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
            }

            return MarketData(
                cities = if (cities.isEmpty()) quoteMap.keys.map { City(it, it, it) } else cities,
                quotes = quoteMap,
                updatedAt = updatedAt,
                fetchedAt = fetchedAt,
            )
        }
    }
}
