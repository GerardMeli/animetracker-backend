package gerard.meli.animetracker.backend.user.service

import gerard.meli.animetracker.backend.security.JwtService
import gerard.meli.animetracker.backend.user.dto.AuthResponse
import gerard.meli.animetracker.backend.user.dto.LoginRequest
import gerard.meli.animetracker.backend.user.dto.RegisterRequest
import gerard.meli.animetracker.backend.user.dto.UserProfileResponse
import gerard.meli.animetracker.backend.user.model.UserAccountEntity
import gerard.meli.animetracker.backend.user.repository.UserAccountRepository
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class AuthService(
    private val userRepository: UserAccountRepository,
    private val jwtService: JwtService
) {
    private val passwordEncoder = BCryptPasswordEncoder()

    @Transactional
    fun register(request: RegisterRequest): AuthResponse {
        val cleanUsername = request.username.trim()
        val cleanEmail = request.email.trim().lowercase()

        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Email already in use")
        }
        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Username already in use")
        }

        val saved = userRepository.save(
            UserAccountEntity(
                username = cleanUsername,
                email = cleanEmail,
                passwordHash = passwordEncoder.encode(request.password)
            )
        )

        val userId = requireNotNull(saved.id)
        val token = jwtService.generateToken(userId, saved.username)
        return AuthResponse(token = token, user = saved.toProfile())
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val identifier = request.emailOrUsername.trim()
        val user = userRepository.findByEmailIgnoreCase(identifier)
            ?: userRepository.findByUsernameIgnoreCase(identifier)
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials")

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials")
        }

        val userId = requireNotNull(user.id)
        val token = jwtService.generateToken(userId, user.username)
        return AuthResponse(token = token, user = user.toProfile())
    }

    @Transactional(readOnly = true)
    fun getProfile(userId: UUID): UserProfileResponse {
        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found") }
        return user.toProfile()
    }

    private fun UserAccountEntity.toProfile(): UserProfileResponse {
        return UserProfileResponse(
            id = requireNotNull(id),
            username = username,
            email = email,
            createdAt = createdAt
        )
    }
}
