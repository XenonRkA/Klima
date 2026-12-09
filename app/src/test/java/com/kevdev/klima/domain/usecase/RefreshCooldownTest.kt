package com.kevdev.klima.domain.usecase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshCooldownTest {

    private val cooldownMillis = 3 * 60 * 1000L
    private var now = 1_800_000_000_000L

    @Test
    fun `first refresh is always allowed`() {
        val cooldown = RefreshCooldown(cooldownMillis) { now }

        assertTrue(cooldown.tryAcquire())
    }

    @Test
    fun `repeated refresh inside the cooldown is rejected`() {
        val cooldown = RefreshCooldown(cooldownMillis) { now }

        assertTrue(cooldown.tryAcquire())
        now += 60_000
        assertFalse(cooldown.tryAcquire())
        now += 60_000
        assertFalse(cooldown.tryAcquire())
    }

    @Test
    fun `refresh at the cooldown boundary is allowed again`() {
        val cooldown = RefreshCooldown(cooldownMillis) { now }

        assertTrue(cooldown.tryAcquire())
        now += cooldownMillis
        assertTrue(cooldown.tryAcquire())
    }

    @Test
    fun `refresh after the cooldown is allowed again`() {
        val cooldown = RefreshCooldown(cooldownMillis) { now }

        assertTrue(cooldown.tryAcquire())
        now += cooldownMillis + 1
        assertTrue(cooldown.tryAcquire())
    }

    @Test
    fun `reset allows an immediate refresh`() {
        val cooldown = RefreshCooldown(cooldownMillis) { now }

        assertTrue(cooldown.tryAcquire())
        assertFalse(cooldown.tryAcquire())
        cooldown.reset()
        assertTrue(cooldown.tryAcquire())
    }

    @Test
    fun `default cooldown is three minutes`() {
        assertTrue(RefreshCooldown.DEFAULT_COOLDOWN_MILLIS == 180_000L)
    }
}
