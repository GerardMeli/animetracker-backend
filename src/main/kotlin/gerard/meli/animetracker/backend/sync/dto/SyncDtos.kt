package gerard.meli.animetracker.backend.sync.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank

data class FavoriteDto(
    val id: Int,
    @field:NotBlank val type: String,
    @field:NotBlank val titre: String,
    val synopsis: String? = null,
    val imageUrl: String? = null,
    val note: Double? = null,
    val statutPersonnel: String = "Prévu",
    val episodesVus: Int = 0,
    val notePersonnelle: Int? = null,
    val genres: String? = null,
    val dureeParEpisode: Int? = null,
    val trailerUrl: String? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val estSerie: Boolean? = null,
    val dateSortie: String? = null,
    val plateforme: String? = null,
    val developpeur: String? = null,
    val source: String? = null,
    val status: String? = null,
    val saison: String? = null,
    val annee: Int? = null,
    val estNouveau: Boolean = false,
    val saisonSuivie: Int? = null,
    val avis: String? = null,
    val dateAjout: Long = System.currentTimeMillis()
)

data class HistoryDto(
    val animeId: Int,
    @field:NotBlank val titre: String,
    val imageUrl: String? = null,
    @field:NotBlank val type: String,
    val estSerie: Boolean = false,
    val dateConsultation: Long = System.currentTimeMillis()
)

data class CollectionItemDto(
    val mediaId: Int,
    @field:NotBlank val type: String,
    @field:NotBlank val titre: String,
    val imageUrl: String? = null,
    val estSerie: Boolean = false,
    val dateAjout: Long = System.currentTimeMillis()
)

data class CollectionDto(
    val id: Long? = null,
    @field:NotBlank val nom: String,
    val dateCreation: Long = System.currentTimeMillis(),
    @field:Valid val items: List<CollectionItemDto> = emptyList()
)

data class FullSyncRequest(
    @field:Valid val favorites: List<FavoriteDto> = emptyList(),
    @field:Valid val history: List<HistoryDto> = emptyList(),
    @field:Valid val collections: List<CollectionDto> = emptyList()
)

data class FullSyncResponse(
    val favorites: List<FavoriteDto>,
    val history: List<HistoryDto>,
    val collections: List<CollectionDto>
)
