package com.kevdev.klima.domain.usecase

/**
 * Guards manual refreshes so repeated pull-to-refresh gestures do not burn the free
 * WeatherAPI / MET Norway quotas. The initial load and city switches are not throttled.
 */
class RefreshCooldown(
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {

    private var lastRefreshAtMillis: Long? = null

    /** Returns `true` and starts a new cooldown window, or `false` while still cooling down. */
    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMillis()
        val last = lastRefreshAtMillis
        if (last != null && now - last < cooldownMillis) return false
        lastRefreshAtMillis = now
        return true
    }

    @Synchronized
    fun reset() {
        lastRefreshAtMillis = null
    }

    companion object {
        /** Three minutes: long enough to protect quotas, short enough to feel responsive. */
        const val DEFAULT_COOLDOWN_MILLIS: Long = 3L * 60L * 1000L
    }
}
