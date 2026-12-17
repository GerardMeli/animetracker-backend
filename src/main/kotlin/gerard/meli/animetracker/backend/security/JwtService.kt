package gerard.meli.animetracker.backend.security

import com.fasterxml.jackson.databind.ObjectMapper
import gerard.meli.animetracker.backend.config.GatewayProperties
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class JwtClaims(
    val userId: UUID,
    val username: String
)

/**
 * Issues and verifies HS256-signed JWT tokens for user authentication.
 */
@Service
class JwtService(
    private val properties: GatewayProperties,
    private val objectMapper: ObjectMapper
) {
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun generateToken(userId: UUID, username: String): String {
        val nowSeconds = Instant.now().epochSecond
        val expSeconds = nowSeconds + (properties.auth.jwtExpirationMs / 1000L).coerceAtLeast(60L)

        val headerJson = objectMapper.writeValueAsBytes(mapOf("alg" to "HS256", "typ" to "JWT"))
        val payloadJson = objectMapper.writeValueAsBytes(
            mapOf(
                "sub" to userId.toString(),
                "username" to username,
                "iat" to nowSeconds,
                "exp" to expSeconds
            )
        )

        val headerPart = encoder.encodeToString(headerJson)
        val payloadPart = encoder.encodeToString(payloadJson)
        val signingInput = "$headerPart.$payloadPart"
        val signature = sign(signingInput)

        return "$signingInput.$signature"
    }

    fun verifyToken(token: String): JwtClaims? {
        val parts = token.split('.')
        if (parts.size != 3) return null

        val signingInput = "${parts[0]}.${parts[1]}"
        val expectedSig = sign(signingInput)
        val validSig = MessageDigest.isEqual(
            expectedSig.toByteArray(StandardCharsets.UTF_8),
            parts[2].toByteArray(StandardCharsets.UTF_8)
        )
        if (!validSig) return null

        return try {
            val payloadBytes = decoder.decode(parts[1])
            val tree = objectMapper.readTree(payloadBytes)
            val exp = tree.get("exp")?.asLong() ?: return null
            if (Instant.now().epochSecond >= exp) return null

            val sub = tree.get("sub")?.asText() ?: return null
            val username = tree.get("username")?.asText() ?: return null
            JwtClaims(userId = UUID.fromString(sub), username = username)
        } catch (_: Exception) {
            null
        }
    }

    private fun sign(data: String): String {
        val secretBytes = properties.auth.jwtSecret.toByteArray(StandardCharsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secretBytes, "HmacSHA256"))
        val signatureBytes = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return encoder.encodeToString(signatureBytes)
    }
}
