package gerard.meli.animetracker.backend.config

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Configures CORS rules for `/api` endpoints based on `gateway.cors` properties.
 */
@Configuration
class CorsConfig(
    private val properties: GatewayProperties
) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        if (!properties.cors.enabled) return

        registry.addMapping("/api/**")
            .allowedOriginPatterns(*properties.cors.allowedOrigins.toTypedArray())
            .allowedMethods(*properties.cors.allowedMethods.toTypedArray())
            .allowedHeaders(*properties.cors.allowedHeaders.toTypedArray())
            .exposedHeaders("X-Gateway-Cache", "Retry-After")
            .maxAge(3600)
    }
}
