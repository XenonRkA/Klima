package com.kevdev.klima.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastTtlTest {

    private val now = 1_800_000_000_000L
    private val ttl = ForecastTtl.DEFAULT_TTL_MILLIS

    @Test
    fun `recent entries are fresh`() {
        assertTrue(ForecastTtl.isFresh(fetchedAtMillis = now - 60_000, nowMillis = now))
    }

    @Test
    fun `entry just before the ttl is still fresh`() {
        assertTrue(ForecastTtl.isFresh(fetchedAtMillis = now - ttl + 1, nowMillis = now))
    }

    @Test
    fun `entry at the ttl boundary is stale`() {
        assertFalse(ForecastTtl.isFresh(fetchedAtMillis = now - ttl, nowMillis = now))
    }

    @Test
    fun `old entries are stale`() {
        assertFalse(ForecastTtl.isFresh(fetchedAtMillis = now - 2 * ttl, nowMillis = now))
    }

    @Test
    fun `future timestamps are treated as fresh`() {
        assertTrue(ForecastTtl.isFresh(fetchedAtMillis = now + 5_000, nowMillis = now))
    }

    @Test
    fun `custom ttl values are respected`() {
        assertFalse(ForecastTtl.isFresh(fetchedAtMillis = now - 10_000, nowMillis = now, ttlMillis = 5_000))
        assertTrue(ForecastTtl.isFresh(fetchedAtMillis = now - 1_000, nowMillis = now, ttlMillis = 5_000))
    }
}
