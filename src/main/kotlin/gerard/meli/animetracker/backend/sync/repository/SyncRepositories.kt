package gerard.meli.animetracker.backend.sync.repository

import gerard.meli.animetracker.backend.sync.model.CollectionRecordEntity
import gerard.meli.animetracker.backend.sync.model.FavoriteEntity
import gerard.meli.animetracker.backend.sync.model.HistoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface FavoriteRepository : JpaRepository<FavoriteEntity, UUID> {
    fun findAllByUserIdOrderByDateAjoutDesc(userId: UUID): List<FavoriteEntity>
    fun findByUserIdAndMediaIdAndType(userId: UUID, mediaId: Int, type: String): FavoriteEntity?
    fun deleteByUserIdAndMediaIdAndType(userId: UUID, mediaId: Int, type: String): Long
}

interface HistoryRepository : JpaRepository<HistoryEntity, UUID> {
    fun findAllByUserIdOrderByDateConsultationDesc(userId: UUID): List<HistoryEntity>
    fun findByUserIdAndAnimeIdAndType(userId: UUID, animeId: Int, type: String): HistoryEntity?
    fun deleteAllByUserId(userId: UUID): Long
}

interface CollectionRecordRepository : JpaRepository<CollectionRecordEntity, Long> {
    fun findAllByUserIdOrderByDateCreationDesc(userId: UUID): List<CollectionRecordEntity>
    fun findByUserIdAndNomIgnoreCase(userId: UUID, nom: String): CollectionRecordEntity?
    fun findByIdAndUserId(id: Long, userId: UUID): CollectionRecordEntity?
}
