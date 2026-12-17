package gerard.meli.animetracker.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "gateway")
class GatewayProperties {
    var security: SecurityProperties = SecurityProperties()
    var auth: AuthProperties = AuthProperties()
    var http: HttpProperties = HttpProperties()
    var retry: RetryProperties = RetryProperties()
    var cors: CorsProperties = CorsProperties()
    var providers: Map<String, ProviderProperties> = emptyMap()
}

class AuthProperties {
    var jwtSecret: String = "change-me-in-production-animetracker-jwt-secret-key-256bits"
    var jwtExpirationMs: Long = 2_592_000_000L // 30 days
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

class RetryProperties {
    var maxRetries: Int = 2
    var initialBackoffMs: Long = 300
    var maxBackoffMs: Long = 2_000
}

class CorsProperties {
    var enabled: Boolean = true
    var allowedOrigins: List<String> = listOf("*")
    var allowedMethods: List<String> = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
    var allowedHeaders: List<String> = listOf("*")
}

data class ProviderProperties(
    var baseUrl: String = "",
    var apiKeyParam: String? = null,
    var apiKeyHeader: String? = null,
    var apiKey: String? = null,
    var cacheTtlSeconds: Long = 300,
    var rateLimitPerSecond: Double = 0.0,
    var rateLimitBurst: Int = 1,
    var rateLimitWaitMs: Long = 3_000
)
