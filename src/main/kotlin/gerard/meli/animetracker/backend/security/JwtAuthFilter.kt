package gerard.meli.animetracker.backend.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Enforces Bearer JWT authentication on user-scoped endpoints (`/api/v1/sync/...` and `/api/v1/auth/me`).
 */
@Component
class JwtAuthFilter(
    private val jwtService: JwtService
) : OncePerRequestFilter() {

    companion object {
        const val ATTR_USER_ID = "authenticatedUserId"
        const val ATTR_USERNAME = "authenticatedUsername"
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val path = request.requestURI
        return !(path.startsWith("/api/v1/sync") || path == "/api/v1/auth/me")
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader(HttpHeaders.AUTHORIZATION).orEmpty()
        if (!authHeader.startsWith("Bearer ", ignoreCase = true)) {
            unauthorized(response, "Missing Bearer token")
            return
        }

        val token = authHeader.substring(7).trim()
        val claims = jwtService.verifyToken(token)
        if (claims == null) {
            unauthorized(response, "Invalid or expired token")
            return
        }

        request.setAttribute(ATTR_USER_ID, claims.userId)
        request.setAttribute(ATTR_USERNAME, claims.username)
        filterChain.doFilter(request, response)
    }

    private fun unauthorized(response: HttpServletResponse, message: String) {
        response.status = HttpStatus.UNAUTHORIZED.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.writer.write("""{"error":"Unauthorized","message":"$message"}""")
    }
}
