package gerard.meli.animetracker.backend.service

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import gerard.meli.animetracker.backend.config.GatewayProperties
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

data class CachedResponse(
    val status: HttpStatusCode,
    val contentType: String?,
    val body: ByteArray
)

/**
 * Maintains a per-provider Caffeine cache with each provider's configured TTL.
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

    private fun cacheFor(provider: String): Cache<String, CachedResponse>? {
        val ttl = properties.providers[provider]?.cacheTtlSeconds ?: return null
        if (ttl <= 0) return null

        return caches.computeIfAbsent(provider) {
            Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(Duration.ofSeconds(ttl))
                .build()
        }
    }
}
