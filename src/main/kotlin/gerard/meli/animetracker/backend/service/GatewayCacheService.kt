package gerard.meli.animetracker.backend.service

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import gerard.meli.animetracker.backend.config.GatewayProperties
import org.springframework.http.HttpStatusCode
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

data class CachedResponse(
    val status: HttpStatusCode,
    val contentType: String?,
    val body: ByteArray
)

data class ProviderCacheStats(
    val provider: String,
    val ttlSeconds: Long,
    val size: Long,
    val hitCount: Long,
    val missCount: Long,
    val hitRate: Double,
    val evictionCount: Long
)

/**
 * Maintains a per-provider Caffeine cache with each provider's configured TTL,
 * stats recording, and manual eviction support.
 */
@Service
class GatewayCacheService(
    private val properties: GatewayProperties
) {
    private val caches = ConcurrentHashMap<String, Cache<String, CachedResponse>>()

    fun get(provider: String, key: String): CachedResponse? {
        return cacheFor(provider)?.getIfPresent(key)
    }

    fun put(provider: String, key: String, response: CachedResponse) {
        cacheFor(provider)?.put(key, response)
    }

    fun evictProvider(provider: String): Boolean {
        val cache = caches[provider] ?: return false
        cache.invalidateAll()
        return true
    }

    fun evictAll(): Int {
        val count = caches.size
        caches.values.forEach { it.invalidateAll() }
        return count
    }

    fun stats(): List<ProviderCacheStats> {
        return properties.providers.keys.sorted().mapNotNull { provider ->
            val ttl = properties.providers[provider]?.cacheTtlSeconds ?: return@mapNotNull null
            if (ttl <= 0) return@mapNotNull null
            val cache = caches[provider]
            val snapshot = cache?.stats()
            ProviderCacheStats(
                provider = provider,
                ttlSeconds = ttl,
                size = cache?.estimatedSize() ?: 0L,
                hitCount = snapshot?.hitCount() ?: 0L,
                missCount = snapshot?.missCount() ?: 0L,
                hitRate = snapshot?.hitRate() ?: 0.0,
                evictionCount = snapshot?.evictionCount() ?: 0L
            )
        }
    }

    private fun cacheFor(provider: String): Cache<String, CachedResponse>? {
        val ttl = properties.providers[provider]?.cacheTtlSeconds ?: return null
        if (ttl <= 0) return null

        return caches.computeIfAbsent(provider) {
            Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(Duration.ofSeconds(ttl))
                .recordStats()
                .build()
        }
    }
}
