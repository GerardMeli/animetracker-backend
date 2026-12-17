package gerard.meli.animetracker.backend.user.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class RegisterRequest(
    @field:NotBlank
    @field:Size(min = 3, max = 64)
    val username: String,

    @field:NotBlank
    @field:Email
    @field:Size(max = 190)
    val email: String,

    @field:NotBlank
    @field:Size(min = 6, max = 128)
    val password: String
)

data class LoginRequest(
    @field:NotBlank
    val emailOrUsername: String,

    @field:NotBlank
    val password: String
)

data class UserProfileResponse(
    val id: UUID,
    val username: String,
    val email: String,
    val createdAt: Instant
)

data class AuthResponse(
    val token: String,
    val user: UserProfileResponse
)
