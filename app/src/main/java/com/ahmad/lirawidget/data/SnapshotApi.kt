package com.ahmad.lirawidget.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/**
 * Fallback data source: SP-Today's public live snapshot used by its website.
 * It is keyless and carries old-lira values, so the values are normalized into
 * the same new-lira API shape that [MarketData.parse] already understands.
 */
object SnapshotApi {
    private const val SNAPSHOT_URL = "https://sse.sp-today.com/snapshot"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val builtInNames = mapOf(
        "damascus" to ("General" to "سوريا - عام"),
        "alhasakah" to ("Al-Hasakah" to "الحسكة"),
    )

    fun fetchNormalized(knownCities: List<City>? = null): String {
        val body = fetchSnapshot()
        val root = JSONObject(body)
        if (!root.optBoolean("ok", false)) throw ApiException("SP-Today snapshot returned an error")
        val data = root.optJSONObject("data") ?: throw ApiException("Snapshot data missing")
        val currencies = data.optJSONObject("currencies")
            ?: throw ApiException("Snapshot currencies missing")

        val knownBySlug = knownCities.orEmpty().associateBy { it.slug }
        val names = mutableMapOf<String, Pair<String, String>>()
        val quotes = JSONObject()

        val keys = currencies.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!key.startsWith("USD:", ignoreCase = true)) continue
            val slug = key.substringAfter(':').trim()
            if (slug.isEmpty()) continue
            val item = currencies.optJSONObject(key) ?: continue
            val buyOld = item.optDouble("buy", Double.NaN)
            val sellOld = item.optDouble("sell", Double.NaN)
            if (!buyOld.isFinite() || !sellOld.isFinite() || buyOld <= 0.0 || sellOld <= 0.0) continue

            val buyNew = buyOld / 100.0
            val sellNew = sellOld / 100.0
            names.putIfAbsent(
                slug,
                knownBySlug[slug]?.let { it.nameEn to it.nameAr }
                    ?: builtInNames[slug]
                    ?: (slug.replaceFirstChar { it.uppercase() } to slug.replaceFirstChar { it.uppercase() }),
            )
            quotes.put(
                slug,
                JSONObject()
                    .put("buy", buyNew)
                    .put("sell", sellNew)
                    .put("change", item.optDouble("change", 0.0))
                    .put("prev_close", buyNew)
                    .put("day_high", sellNew)
                    .put("day_low", buyNew)
                    .put("change_week", 0.0)
                    .put("change_month", 0.0)
                    .put("change_year", 0.0),
            )
        }
        if (quotes.length() == 0) throw ApiException("No USD quotes in snapshot")

        val cities = JSONArray()
        names.forEach { (slug, namesPair) ->
            cities.put(
                JSONObject()
                    .put("slug", slug)
                    .put("name_en", namesPair.first)
                    .put("name_ar", namesPair.second),
            )
        }
        val usd = JSONObject()
            .put("code", "USD")
            .put("slug", "us-dollar")
            .put("name", "دولار أمريكي")
            .put("name_ar", "دولار أمريكي")
            .put("symbol", "USD")
            .put("cities", quotes)

        val normalized = JSONObject()
            .put("unit", "new")
            .put("updated_at", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            .put("cities", cities)
            .put("currencies", JSONArray().put(usd))

        return JSONObject().put("ok", true).put("data", normalized).toString()
    }

    private fun fetchSnapshot(): String {
        val connection = (URL(SNAPSHOT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LiraWidget/1.0 (Android)")
        }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw ApiException("SP-Today snapshot returned HTTP $status")
            if (body.isBlank()) throw ApiException("SP-Today snapshot returned an empty response")
            body
        } finally {
            connection.disconnect()
        }
    }
}
