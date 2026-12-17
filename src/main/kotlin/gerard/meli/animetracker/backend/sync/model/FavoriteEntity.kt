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
    name = "user_favorites",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_fav_user_media", columnNames = ["user_id", "media_id", "media_type"])
    ]
)
class FavoriteEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null,

    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0, 0),

    @Column(name = "media_id", nullable = false)
    var mediaId: Int = 0,

    @Column(name = "media_type", nullable = false, length = 32)
    var type: String = "",

    @Column(nullable = false, length = 500)
    var titre: String = "",

    @Column(columnDefinition = "TEXT")
    var synopsis: String? = null,

    @Column(length = 1000)
    var imageUrl: String? = null,

    var note: Double? = null,

    @Column(nullable = false, length = 64)
    var statutPersonnel: String = "Prévu",

    @Column(nullable = false)
    var episodesVus: Int = 0,

    var notePersonnelle: Int? = null,

    @Column(length = 1000)
    var genres: String? = null,

    var dureeParEpisode: Int? = null,

    @Column(length = 1000)
    var trailerUrl: String? = null,

    var episodes: Int? = null,
    var chapters: Int? = null,
    var volumes: Int? = null,
    var estSerie: Boolean? = null,

    @Column(length = 64)
    var dateSortie: String? = null,

    @Column(length = 255)
    var plateforme: String? = null,

    @Column(length = 255)
    var developpeur: String? = null,

    @Column(length = 128)
    var source: String? = null,

    @Column(length = 128)
    var status: String? = null,

    @Column(length = 64)
    var saison: String? = null,

    var annee: Int? = null,

    @Column(nullable = false)
    var estNouveau: Boolean = false,

    var saisonSuivie: Int? = null,

    @Column(columnDefinition = "TEXT")
    var avis: String? = null,

    @Column(nullable = false)
    var dateAjout: Long = System.currentTimeMillis(),

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)
