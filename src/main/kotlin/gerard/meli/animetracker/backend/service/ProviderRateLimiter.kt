package gerard.meli.animetracker.backend.service

import gerard.meli.animetracker.backend.config.GatewayProperties
import org.springframework.stereotype.Service
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.ceil
import kotlin.math.min

data class RateLimitDecision(
    val allowed: Boolean,
    val retryAfterSeconds: Long = 0
)

/**
 * Token-bucket rate limiter per provider to protect upstream APIs (e.g. Jikan, AniList)
 * from burst 429 errors.
 */
@Service
class ProviderRateLimiter(
    private val properties: GatewayProperties
) {
    private val buckets = ConcurrentHashMap<String, TokenBucket>()

    fun acquire(provider: String): RateLimitDecision {
        val cfg = properties.providers[provider] ?: return RateLimitDecision(allowed = true)
        if (cfg.rateLimitPerSecond <= 0.0) {
            return RateLimitDecision(allowed = true)
        }

        val bucket = buckets.computeIfAbsent(provider) {
            TokenBucket(
                refillRatePerSecond = cfg.rateLimitPerSecond,
                capacity = cfg.rateLimitBurst.coerceAtLeast(1).toDouble()
            )
        }

        val waitMs = cfg.rateLimitWaitMs.coerceAtLeast(0)
        return bucket.tryAcquire(waitMs)
    }

    internal class TokenBucket(
        private val refillRatePerSecond: Double,
        private val capacity: Double,
        private val nanoTimeProvider: () -> Long = System::nanoTime
    ) {
        private val lock = ReentrantLock()
        private var tokens: Double = capacity
        private var lastRefillNanos: Long = nanoTimeProvider()

        fun tryAcquire(maxWaitMs: Long): RateLimitDecision {
            val deadlineNanos = nanoTimeProvider() + maxWaitMs * 1_000_000L

            while (true) {
                var sleepMs: Long
                lock.withLock {
                    refill()
                    if (tokens >= 1.0) {
                        tokens -= 1.0
                        return RateLimitDecision(allowed = true)
                    }

                    val missingTokens = 1.0 - tokens
                    val neededNanos = ((missingTokens / refillRatePerSecond) * 1_000_000_000.0).toLong()
                    val now = nanoTimeProvider()
                    val remainingWaitNanos = deadlineNanos - now
                    if (remainingWaitNanos <= 0 || neededNanos > remainingWaitNanos) {
                        val retrySeconds = ceil(missingTokens / refillRatePerSecond).toLong().coerceAtLeast(1)
                        return RateLimitDecision(allowed = false, retryAfterSeconds = retrySeconds)
                    }

                    sleepMs = (neededNanos / 1_000_000L).coerceAtLeast(1)
                }

                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return RateLimitDecision(allowed = false, retryAfterSeconds = 1)
                }
            }
        }

        private fun refill() {
            val now = nanoTimeProvider()
            val elapsedSeconds = (now - lastRefillNanos).coerceAtLeast(0) / 1_000_000_000.0
            if (elapsedSeconds > 0.0) {
                tokens = min(capacity, tokens + elapsedSeconds * refillRatePerSecond)
                lastRefillNanos = now
            }
        }
    }
}
