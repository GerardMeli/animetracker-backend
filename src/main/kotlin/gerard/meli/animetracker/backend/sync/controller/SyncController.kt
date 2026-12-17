package gerard.meli.animetracker.backend.sync.controller

import gerard.meli.animetracker.backend.security.JwtAuthFilter
import gerard.meli.animetracker.backend.sync.dto.CollectionDto
import gerard.meli.animetracker.backend.sync.dto.FavoriteDto
import gerard.meli.animetracker.backend.sync.dto.FullSyncRequest
import gerard.meli.animetracker.backend.sync.dto.FullSyncResponse
import gerard.meli.animetracker.backend.sync.dto.HistoryDto
import gerard.meli.animetracker.backend.sync.service.SyncService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/sync")
class SyncController(
    private val syncService: SyncService
) {

    @PostMapping("/full")
    fun fullSync(
        request: HttpServletRequest,
        @Valid @RequestBody body: FullSyncRequest
    ): FullSyncResponse {
        return syncService.fullSync(currentUserId(request), body)
    }

    @GetMapping("/favorites")
    fun getFavorites(request: HttpServletRequest): List<FavoriteDto> {
        return syncService.getFavorites(currentUserId(request))
    }

    @PutMapping("/favorites")
    fun upsertFavorites(
        request: HttpServletRequest,
        @Valid @RequestBody items: List<FavoriteDto>
    ): List<FavoriteDto> {
        return syncService.upsertFavorites(currentUserId(request), items)
    }

    @DeleteMapping("/favorites/{type}/{mediaId}")
    fun deleteFavorite(
        request: HttpServletRequest,
        @PathVariable type: String,
        @PathVariable mediaId: Int
    ): ResponseEntity<Map<String, Any>> {
        val deleted = syncService.deleteFavorite(currentUserId(request), type, mediaId)
        if (!deleted) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(mapOf("error" to "Favorite not found", "type" to type, "mediaId" to mediaId))
        }
        return ResponseEntity.ok(mapOf("deleted" to true, "type" to type, "mediaId" to mediaId))
    }

    @GetMapping("/history")
    fun getHistory(request: HttpServletRequest): List<HistoryDto> {
        return syncService.getHistory(currentUserId(request))
    }

    @PutMapping("/history")
    fun upsertHistory(
        request: HttpServletRequest,
        @Valid @RequestBody items: List<HistoryDto>
    ): List<HistoryDto> {
        return syncService.upsertHistory(currentUserId(request), items)
    }

    @DeleteMapping("/history")
    fun clearHistory(request: HttpServletRequest): Map<String, Any> {
        val deletedCount = syncService.clearHistory(currentUserId(request))
        return mapOf("deletedCount" to deletedCount)
    }

    @GetMapping("/collections")
    fun getCollections(request: HttpServletRequest): List<CollectionDto> {
        return syncService.getCollections(currentUserId(request))
    }

    @PutMapping("/collections")
    fun upsertCollections(
        request: HttpServletRequest,
        @Valid @RequestBody collections: List<CollectionDto>
    ): List<CollectionDto> {
        return syncService.upsertCollections(currentUserId(request), collections)
    }

    @DeleteMapping("/collections/{collectionId}")
    fun deleteCollection(
        request: HttpServletRequest,
        @PathVariable collectionId: Long
    ): ResponseEntity<Map<String, Any>> {
        val deleted = syncService.deleteCollection(currentUserId(request), collectionId)
        if (!deleted) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(mapOf("error" to "Collection not found", "collectionId" to collectionId))
        }
        return ResponseEntity.ok(mapOf("deleted" to true, "collectionId" to collectionId))
    }

    private fun currentUserId(request: HttpServletRequest): UUID {
        return request.getAttribute(JwtAuthFilter.ATTR_USER_ID) as UUID
    }
}
