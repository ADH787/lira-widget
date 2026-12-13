package com.ahmad.lirawidget.data

import com.ahmad.lirawidget.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

class MissingApiKeyException : IllegalStateException("SP-Today API key is missing")

class ApiException(message: String) : IllegalStateException(message)

object ApiClient {
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000

    fun fetchLatest(): String {
        val apiKey = BuildConfig.SPTODAY_API_KEY.trim()
        if (apiKey.isEmpty()) throw MissingApiKeyException()

        val connection = (URL("${BuildConfig.SPTODAY_BASE_URL}/api/v1/currencies?unit=new")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-API-Key", apiKey)
            setRequestProperty("User-Agent", "LiraWidget/1.0 (Android)")
        }

        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw ApiException("SP-Today returned HTTP $status")
            }
            if (body.isBlank()) throw ApiException("SP-Today returned an empty response")
            body
        } finally {
            connection.disconnect()
        }
    }
}
