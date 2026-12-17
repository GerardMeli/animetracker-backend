package gerard.meli.animetracker.backend.sync.model

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "user_collections",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_col_user_name", columnNames = ["user_id", "nom"])
    ]
)
class CollectionRecordEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0, 0),

    @Column(nullable = false, length = 200)
    var nom: String = "",

    @Column(nullable = false)
    var dateCreation: Long = System.currentTimeMillis(),

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now(),

    @OneToMany(mappedBy = "collection", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.EAGER)
    var items: MutableList<CollectionItemRecordEntity> = mutableListOf()
)

@Entity
@Table(
    name = "user_collection_items",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_col_item", columnNames = ["collection_id", "media_id", "media_type"])
    ]
)
class CollectionItemRecordEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collection_id", nullable = false)
    var collection: CollectionRecordEntity? = null,

    @Column(name = "media_id", nullable = false)
    var mediaId: Int = 0,

    @Column(name = "media_type", nullable = false, length = 32)
    var type: String = "",

    @Column(nullable = false, length = 500)
    var titre: String = "",

    @Column(length = 1000)
    var imageUrl: String? = null,

    @Column(nullable = false)
    var estSerie: Boolean = false,

    @Column(nullable = false)
    var dateAjout: Long = System.currentTimeMillis()
)
