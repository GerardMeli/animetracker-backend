package gerard.meli.animetracker.backend.sync.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "user_history",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_hist_user_media", columnNames = ["user_id", "anime_id", "media_type"])
    ]
)
class HistoryEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null,

    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0, 0),

    @Column(name = "anime_id", nullable = false)
    var animeId: Int = 0,

    @Column(nullable = false, length = 500)
    var titre: String = "",

    @Column(length = 1000)
    var imageUrl: String? = null,

    @Column(name = "media_type", nullable = false, length = 32)
    var type: String = "",

    @Column(nullable = false)
    var estSerie: Boolean = false,

    @Column(nullable = false)
    var dateConsultation: Long = System.currentTimeMillis(),

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)
