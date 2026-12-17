package gerard.meli.animetracker.backend.user.controller

import gerard.meli.animetracker.backend.security.JwtAuthFilter
import gerard.meli.animetracker.backend.user.dto.AuthResponse
import gerard.meli.animetracker.backend.user.dto.LoginRequest
import gerard.meli.animetracker.backend.user.dto.RegisterRequest
import gerard.meli.animetracker.backend.user.dto.UserProfileResponse
import gerard.meli.animetracker.backend.user.service.AuthService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService
) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<AuthResponse> {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request))
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse {
        return authService.login(request)
    }

    @GetMapping("/me")
    fun me(request: HttpServletRequest): UserProfileResponse {
        val userId = request.getAttribute(JwtAuthFilter.ATTR_USER_ID) as UUID
        return authService.getProfile(userId)
    }
}
