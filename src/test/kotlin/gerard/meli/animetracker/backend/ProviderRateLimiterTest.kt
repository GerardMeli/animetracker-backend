package gerard.meli.animetracker.backend

import gerard.meli.animetracker.backend.service.ProviderRateLimiter
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicLong

class ProviderRateLimiterTest {

    @Test
    fun `token bucket allows burst then rejects when wait time is zero`() {
        val fakeClock = AtomicLong(1_000_000_000L)
        val bucket = ProviderRateLimiter.TokenBucket(
            refillRatePerSecond = 2.0,
            capacity = 2.0,
            nanoTimeProvider = { fakeClock.get() }
        )

        assertTrue(bucket.tryAcquire(0).allowed)
        assertTrue(bucket.tryAcquire(0).allowed)

        val third = bucket.tryAcquire(0)
        assertFalse(third.allowed)
        assertTrue(third.retryAfterSeconds >= 1)

        // Advance clock by 0.6s -> 1.2 tokens refilled
        fakeClock.addAndGet(600_000_000L)
        assertTrue(bucket.tryAcquire(0).allowed)
    }
}
