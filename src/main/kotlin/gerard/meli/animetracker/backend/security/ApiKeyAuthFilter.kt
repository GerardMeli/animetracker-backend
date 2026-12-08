package gerard.meli.animetracker.backend.security

import gerard.meli.animetracker.backend.config.GatewayProperties
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Protects `/api` endpoints with a shared app API key when `gateway.security.enabled=true`.
 */
@Component
class ApiKeyAuthFilter(
    private val properties: GatewayProperties
) : OncePerRequestFilter() {

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        if (!properties.security.enabled) return true
        return !request.requestURI.startsWith("/api/")
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val expectedKey = properties.security.apiKey
        val providedKey = request.getHeader(properties.security.headerName).orEmpty()

        val valid = expectedKey.isNotBlank() && MessageDigest.isEqual(
            expectedKey.toByteArray(StandardCharsets.UTF_8),
            providedKey.toByteArray(StandardCharsets.UTF_8)
        )

        if (!valid) {
            response.status = HttpStatus.UNAUTHORIZED.value()
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.writer.write("""{"error":"Unauthorized","message":"Missing or invalid ${properties.security.headerName}"}""")
            return
        }

        filterChain.doFilter(request, response)
    }
}
