package com.kevdev.klima.data.local

/**
 * Cache freshness policy. Cached forecasts are reused for [DEFAULT_TTL_MILLIS] to protect
 * free-tier quotas; manual refresh bypasses this check.
 */
object ForecastTtl {
    const val DEFAULT_TTL_MILLIS: Long = 30L * 60L * 1000L

    fun isFresh(
        fetchedAtMillis: Long,
        nowMillis: Long,
        ttlMillis: Long = DEFAULT_TTL_MILLIS,
    ): Boolean = nowMillis - fetchedAtMillis < ttlMillis
}
