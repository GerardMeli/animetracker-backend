package gerard.meli.animetracker.backend.user.repository

import gerard.meli.animetracker.backend.user.model.UserAccountEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface UserAccountRepository : JpaRepository<UserAccountEntity, UUID> {
    fun existsByEmailIgnoreCase(email: String): Boolean
    fun existsByUsernameIgnoreCase(username: String): Boolean
    fun findByEmailIgnoreCase(email: String): UserAccountEntity?
    fun findByUsernameIgnoreCase(username: String): UserAccountEntity?
}
