package gerard.meli.animetracker.backend.sync.service

import gerard.meli.animetracker.backend.sync.dto.CollectionDto
import gerard.meli.animetracker.backend.sync.dto.CollectionItemDto
import gerard.meli.animetracker.backend.sync.dto.FavoriteDto
import gerard.meli.animetracker.backend.sync.dto.FullSyncRequest
import gerard.meli.animetracker.backend.sync.dto.FullSyncResponse
import gerard.meli.animetracker.backend.sync.dto.HistoryDto
import gerard.meli.animetracker.backend.sync.model.CollectionItemRecordEntity
import gerard.meli.animetracker.backend.sync.model.CollectionRecordEntity
import gerard.meli.animetracker.backend.sync.model.FavoriteEntity
import gerard.meli.animetracker.backend.sync.model.HistoryEntity
import gerard.meli.animetracker.backend.sync.repository.CollectionRecordRepository
import gerard.meli.animetracker.backend.sync.repository.FavoriteRepository
import gerard.meli.animetracker.backend.sync.repository.HistoryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class SyncService(
    private val favoriteRepository: FavoriteRepository,
    private val historyRepository: HistoryRepository,
    private val collectionRepository: CollectionRecordRepository
) {

    @Transactional(readOnly = true)
    fun getFavorites(userId: UUID): List<FavoriteDto> {
        return favoriteRepository.findAllByUserIdOrderByDateAjoutDesc(userId).map { it.toDto() }
    }

    @Transactional
    fun upsertFavorites(userId: UUID, items: List<FavoriteDto>): List<FavoriteDto> {
        val now = Instant.now()
        items.forEach { dto ->
            val entity = favoriteRepository.findByUserIdAndMediaIdAndType(userId, dto.id, dto.type)
                ?: FavoriteEntity(userId = userId, mediaId = dto.id, type = dto.type)

            entity.titre = dto.titre
            entity.synopsis = dto.synopsis
            entity.imageUrl = dto.imageUrl
            entity.note = dto.note
            entity.statutPersonnel = dto.statutPersonnel
            entity.episodesVus = dto.episodesVus
            entity.notePersonnelle = dto.notePersonnelle
            entity.genres = dto.genres
            entity.dureeParEpisode = dto.dureeParEpisode
            entity.trailerUrl = dto.trailerUrl
            entity.episodes = dto.episodes
            entity.chapters = dto.chapters
            entity.volumes = dto.volumes
            entity.estSerie = dto.estSerie
            entity.dateSortie = dto.dateSortie
            entity.plateforme = dto.plateforme
            entity.developpeur = dto.developpeur
            entity.source = dto.source
            entity.status = dto.status
            entity.saison = dto.saison
            entity.annee = dto.annee
            entity.estNouveau = dto.estNouveau
            entity.saisonSuivie = dto.saisonSuivie
            entity.avis = dto.avis
            entity.dateAjout = dto.dateAjout
            entity.updatedAt = now

            favoriteRepository.save(entity)
        }
        return getFavorites(userId)
    }

    @Transactional
    fun deleteFavorite(userId: UUID, type: String, mediaId: Int): Boolean {
        return favoriteRepository.deleteByUserIdAndMediaIdAndType(userId, mediaId, type) > 0
    }

    @Transactional(readOnly = true)
    fun getHistory(userId: UUID): List<HistoryDto> {
        return historyRepository.findAllByUserIdOrderByDateConsultationDesc(userId).map { it.toDto() }
    }

    @Transactional
    fun upsertHistory(userId: UUID, items: List<HistoryDto>): List<HistoryDto> {
        val now = Instant.now()
        items.forEach { dto ->
            val existing = historyRepository.findByUserIdAndAnimeIdAndType(userId, dto.animeId, dto.type)
            val entity = existing ?: HistoryEntity(userId = userId, animeId = dto.animeId, type = dto.type)

            entity.titre = dto.titre
            entity.imageUrl = dto.imageUrl
            entity.estSerie = dto.estSerie
            if (existing == null || dto.dateConsultation >= existing.dateConsultation) {
                entity.dateConsultation = dto.dateConsultation
            }
            entity.updatedAt = now

            historyRepository.save(entity)
        }
        return getHistory(userId)
    }

    @Transactional
    fun clearHistory(userId: UUID): Long {
        return historyRepository.deleteAllByUserId(userId)
    }

    @Transactional(readOnly = true)
    fun getCollections(userId: UUID): List<CollectionDto> {
        return collectionRepository.findAllByUserIdOrderByDateCreationDesc(userId).map { it.toDto() }
    }

    @Transactional
    fun upsertCollections(userId: UUID, collections: List<CollectionDto>): List<CollectionDto> {
        val now = Instant.now()
        collections.forEach { dto ->
            val existing = dto.id?.let { collectionRepository.findByIdAndUserId(it, userId) }
                ?: collectionRepository.findByUserIdAndNomIgnoreCase(userId, dto.nom.trim())

            val entity = existing ?: CollectionRecordEntity(
                userId = userId,
                nom = dto.nom.trim(),
                dateCreation = dto.dateCreation
            )

            entity.nom = dto.nom.trim()
            entity.updatedAt = now

            val existingByKey = entity.items.associateBy { "${it.type}:${it.mediaId}" }
            dto.items.forEach { itemDto ->
                val key = "${itemDto.type}:${itemDto.mediaId}"
                val existingItem = existingByKey[key]
                if (existingItem != null) {
                    existingItem.titre = itemDto.titre
                    existingItem.imageUrl = itemDto.imageUrl
                    existingItem.estSerie = itemDto.estSerie
                } else {
                    entity.items.add(
                        CollectionItemRecordEntity(
                            collection = entity,
                            mediaId = itemDto.mediaId,
                            type = itemDto.type,
                            titre = itemDto.titre,
                            imageUrl = itemDto.imageUrl,
                            estSerie = itemDto.estSerie,
                            dateAjout = itemDto.dateAjout
                        )
                    )
                }
            }

            collectionRepository.save(entity)
        }
        return getCollections(userId)
    }

    @Transactional
    fun deleteCollection(userId: UUID, collectionId: Long): Boolean {
        val entity = collectionRepository.findByIdAndUserId(collectionId, userId) ?: return false
        collectionRepository.delete(entity)
        return true
    }

    @Transactional
    fun fullSync(userId: UUID, request: FullSyncRequest): FullSyncResponse {
        val favorites = upsertFavorites(userId, request.favorites)
        val history = upsertHistory(userId, request.history)
        val collections = upsertCollections(userId, request.collections)
        return FullSyncResponse(
            favorites = favorites,
            history = history,
            collections = collections
        )
    }

    private fun FavoriteEntity.toDto() = FavoriteDto(
        id = mediaId,
        type = type,
        titre = titre,
        synopsis = synopsis,
        imageUrl = imageUrl,
        note = note,
        statutPersonnel = statutPersonnel,
        episodesVus = episodesVus,
        notePersonnelle = notePersonnelle,
        genres = genres,
        dureeParEpisode = dureeParEpisode,
        trailerUrl = trailerUrl,
        episodes = episodes,
        chapters = chapters,
        volumes = volumes,
        estSerie = estSerie,
        dateSortie = dateSortie,
        plateforme = plateforme,
        developpeur = developpeur,
        source = source,
        status = status,
        saison = saison,
        annee = annee,
        estNouveau = estNouveau,
        saisonSuivie = saisonSuivie,
        avis = avis,
        dateAjout = dateAjout
    )

    private fun HistoryEntity.toDto() = HistoryDto(
        animeId = animeId,
        titre = titre,
        imageUrl = imageUrl,
        type = type,
        estSerie = estSerie,
        dateConsultation = dateConsultation
    )

    private fun CollectionRecordEntity.toDto() = CollectionDto(
        id = id,
        nom = nom,
        dateCreation = dateCreation,
        items = items.sortedByDescending { it.dateAjout }.map {
            CollectionItemDto(
                mediaId = it.mediaId,
                type = it.type,
                titre = it.titre,
                imageUrl = it.imageUrl,
                estSerie = it.estSerie,
                dateAjout = it.dateAjout
            )
        }
    )
}
