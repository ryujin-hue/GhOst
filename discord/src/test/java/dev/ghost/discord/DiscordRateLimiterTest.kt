package dev.ghost.discord

import dev.ghost.core.util.TimeProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ujian penghad kadar hantaran webhook Discord.
 */
class DiscordRateLimiterTest {

    private class FakeClock(var now: Long = 0L) : TimeProvider {
        override fun nowMillis(): Long = now
    }

    @Test
    fun `hanya tiga puluh permintaan setiap minit dibenarkan`() {
        val clock = FakeClock()
        val limiter = DiscordRateLimiter(clock)

        repeat(30) { index ->
            assertTrue("permintaan #$index sepatutnya dibenarkan", limiter.tryAcquire(1L, 30))
        }
        assertFalse(limiter.tryAcquire(1L, 30))
    }

    @Test
    fun `sliding window melepaskan token selepas enam puluh saat`() {
        val clock = FakeClock()
        val limiter = DiscordRateLimiter(clock)

        repeat(30) { limiter.tryAcquire(1L, 30) }
        assertFalse(limiter.tryAcquire(1L, 30))

        clock.now += 60_001L
        assertTrue(limiter.tryAcquire(1L, 30))
    }

    @Test
    fun `webhook berasingan tidak berkongsi token`() {
        val clock = FakeClock()
        val limiter = DiscordRateLimiter(clock)

        repeat(30) { limiter.tryAcquire(1L, 30) }
        assertFalse(limiter.tryAcquire(1L, 30))
        assertTrue(limiter.tryAcquire(2L, 30))
    }
}
