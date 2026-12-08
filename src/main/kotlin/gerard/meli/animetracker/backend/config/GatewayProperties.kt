package gerard.meli.animetracker.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "gateway")
class GatewayProperties {
    var security: SecurityProperties = SecurityProperties()
    var http: HttpProperties = HttpProperties()
    var providers: Map<String, ProviderProperties> = emptyMap()
}

class SecurityProperties {
    var enabled: Boolean = false
    var headerName: String = "X-App-Key"
    var apiKey: String = ""
}

class HttpProperties {
    var connectTimeoutMs: Long = 10_000
    var readTimeoutMs: Long = 20_000
}

data class ProviderProperties(
    var baseUrl: String = "",
    var apiKeyParam: String? = null,
    var apiKey: String? = null,
    var cacheTtlSeconds: Long = 300
)
