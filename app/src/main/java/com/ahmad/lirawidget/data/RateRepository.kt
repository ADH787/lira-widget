package com.ahmad.lirawidget.data

import android.content.Context
import com.ahmad.lirawidget.BuildConfig

object RateRepository {
    private const val PREFS = "lira_market"
    private const val KEY_RAW = "raw"
    private const val KEY_FETCHED_AT = "fetched_at"
    private const val KEY_FAILED_AT = "failed_at"
    private const val KEY_LAST_REQUEST_AT = "last_request_at"
    private const val AUTO_REQUEST_THROTTLE_MS = 2 * 60 * 1000L

    @Volatile
    private var memoRaw: String? = null

    @Volatile
    private var memoFetchedAt: Long = 0

    @Volatile
    private var memoData: MarketData? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasApiKey(): Boolean = BuildConfig.SPTODAY_API_KEY.isNotBlank()

    @Synchronized
    fun cached(context: Context): MarketData? {
        val p = prefs(context)
        val raw = p.getString(KEY_RAW, null) ?: return null
        val fetchedAt = p.getLong(KEY_FETCHED_AT, 0L)
        if (memoRaw == raw && memoFetchedAt == fetchedAt) return memoData
        return try {
            val parsed = MarketData.parse(raw, fetchedAt)
            memoRaw = raw
            memoFetchedAt = fetchedAt
            memoData = parsed
            parsed
        } catch (_: Exception) {
            null
        }
    }


    /**
     * Refresh from the keyed API first, then fall back to SP-Today's public
     * live snapshot when the API is unavailable or its quota is exhausted.
     */
    fun refresh(context: Context): MarketData {
        val appContext = context.applicationContext
        var primaryFailure: Exception? = null

        if (hasApiKey()) {
            try {
                return save(appContext, ApiClient.fetchLatest())
            } catch (exception: Exception) {
                primaryFailure = exception
            }
        }

        return try {
            val knownCities = cached(appContext)?.cities
            save(appContext, SnapshotApi.fetchNormalized(knownCities))
        } catch (fallbackFailure: Exception) {
            if (primaryFailure != null) {
                fallbackFailure.addSuppressed(primaryFailure)
            }
            throw fallbackFailure
        }
    }

    @Synchronized
    fun save(context: Context, raw: String): MarketData {
        val fetchedAt = System.currentTimeMillis()
        val parsed = MarketData.parse(raw, fetchedAt)
        prefs(context).edit()
            .putString(KEY_RAW, raw)
            .putLong(KEY_FETCHED_AT, fetchedAt)
            .putLong(KEY_FAILED_AT, 0L)
            .apply()
        memoRaw = raw
        memoFetchedAt = fetchedAt
        memoData = parsed
        return parsed
    }

    fun markRefreshFailure(context: Context) {
        prefs(context).edit().putLong(KEY_FAILED_AT, System.currentTimeMillis()).apply()
    }

    fun lastRefreshFailed(context: Context): Boolean {
        val p = prefs(context)
        val failedAt = p.getLong(KEY_FAILED_AT, 0L)
        if (failedAt == 0L) return false
        val fetchedAt = p.getLong(KEY_FETCHED_AT, 0L)
        return fetchedAt == 0L || failedAt > fetchedAt
    }

    fun markRequest(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_REQUEST_AT, System.currentTimeMillis()).apply()
    }

    fun canAutoRequest(context: Context): Boolean {
        val lastRequest = prefs(context).getLong(KEY_LAST_REQUEST_AT, 0L)
        return System.currentTimeMillis() - lastRequest >= AUTO_REQUEST_THROTTLE_MS
    }

    fun cacheAgeMillis(context: Context): Long? {
        val fetchedAt = prefs(context).getLong(KEY_FETCHED_AT, 0L)
        if (fetchedAt == 0L) return null
        return (System.currentTimeMillis() - fetchedAt).coerceAtLeast(0L)
    }
}
