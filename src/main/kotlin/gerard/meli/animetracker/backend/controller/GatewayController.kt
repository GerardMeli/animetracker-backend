package gerard.meli.animetracker.backend.controller

import gerard.meli.animetracker.backend.config.GatewayProperties
import gerard.meli.animetracker.backend.service.GatewayCacheService
import gerard.meli.animetracker.backend.service.ProviderCacheStats
import gerard.meli.animetracker.backend.service.ProxyService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RestController

data class ProviderStatus(
    val name: String,
    val baseUrl: String,
    val cacheTtlSeconds: Long,
    val rateLimitPerSecond: Double,
    val requiresApiKey: Boolean,
    val apiKeyConfigured: Boolean
)

@RestController
@RequestMapping("/api/v1")
class GatewayController(
    private val proxyService: ProxyService,
    private val cacheService: GatewayCacheService,
    private val properties: GatewayProperties
) {

    @GetMapping("/providers")
    fun listProviders(): List<ProviderStatus> {
        return properties.providers.entries.sortedBy { it.key }.map { (name, cfg) ->
            ProviderStatus(
                name = name,
                baseUrl = cfg.baseUrl,
                cacheTtlSeconds = cfg.cacheTtlSeconds,
                rateLimitPerSecond = cfg.rateLimitPerSecond,
                requiresApiKey = !cfg.apiKeyParam.isNullOrBlank() || !cfg.apiKeyHeader.isNullOrBlank(),
                apiKeyConfigured = !cfg.apiKey.isNullOrBlank()
            )
        }
    }

    @GetMapping("/cache/stats")
    fun cacheStats(): List<ProviderCacheStats> {
        return cacheService.stats()
    }

    @DeleteMapping("/cache")
    fun evictAllCaches(): Map<String, Any> {
        val count = cacheService.evictAll()
        return mapOf("evictedCaches" to count)
    }

    @DeleteMapping("/cache/{provider}")
    fun evictProviderCache(@PathVariable provider: String): ResponseEntity<Map<String, Any>> {
        if (!properties.providers.containsKey(provider)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(mapOf("error" to "Unknown provider", "provider" to provider))
        }
        val evicted = cacheService.evictProvider(provider)
        return ResponseEntity.ok(mapOf("provider" to provider, "evicted" to evicted))
    }

    @RequestMapping(
        value = ["/{provider}", "/{provider}/**"],
        method = [RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE]
    )
    fun proxyRequest(
        @PathVariable provider: String,
        request: HttpServletRequest,
        @RequestBody(required = false) body: ByteArray?
    ): ResponseEntity<ByteArray> {
        val prefix = "/api/v1/$provider"
        val subPath = request.requestURI.removePrefix(prefix)
        return proxyService.forward(provider, subPath, request, body)
    }
}
