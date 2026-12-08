package gerard.meli.animetracker.backend.controller

import gerard.meli.animetracker.backend.config.GatewayProperties
import gerard.meli.animetracker.backend.service.ProxyService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ResponseEntity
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
    val requiresApiKey: Boolean,
    val apiKeyConfigured: Boolean
)

@RestController
@RequestMapping("/api/v1")
class GatewayController(
    private val proxyService: ProxyService,
    private val properties: GatewayProperties
) {

    @GetMapping("/providers")
    fun listProviders(): List<ProviderStatus> {
        return properties.providers.entries.sortedBy { it.key }.map { (name, cfg) ->
            ProviderStatus(
                name = name,
                baseUrl = cfg.baseUrl,
                cacheTtlSeconds = cfg.cacheTtlSeconds,
                requiresApiKey = !cfg.apiKeyParam.isNullOrBlank(),
                apiKeyConfigured = !cfg.apiKey.isNullOrBlank()
            )
        }
    }

    @RequestMapping(
        value = ["/{provider}", "/{provider}/**"],
        method = [RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE]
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
