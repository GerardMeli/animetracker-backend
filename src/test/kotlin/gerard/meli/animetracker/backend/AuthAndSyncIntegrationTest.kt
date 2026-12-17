package gerard.meli.animetracker.backend

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndSyncIntegrationTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    private fun registerAndGetToken(username: String, email: String, password: String = "secret123"): String {
        val result = mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("username" to username, "email" to email, "password" to password)
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.token") { exists() }
            jsonPath("$.user.username") { value(username) }
        }.andReturn()

        return objectMapper.readTree(result.response.contentAsString).get("token").asText()
    }

    @Test
    fun `register login and me flow works and rejects invalid credentials`() {
        val token = registerAndGetToken("gerard", "gerard@example.com", "my-pass-123")

        // Duplicate email returns 409
        mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"username":"other","email":"gerard@example.com","password":"password123"}"""
        }.andExpect {
            status { isConflict() }
        }

        // Login with username succeeds
        mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"emailOrUsername":"gerard","password":"my-pass-123"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.token") { exists() }
        }

        // Wrong password fails with 401
        mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"emailOrUsername":"gerard","password":"wrong"}"""
        }.andExpect {
            status { isUnauthorized() }
        }

        // /me requires Bearer token
        mockMvc.get("/api/v1/auth/me")
            .andExpect { status { isUnauthorized() } }

        mockMvc.get("/api/v1/auth/me") {
            header("Authorization", "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value("gerard@example.com") }
        }
    }

    @Test
    fun `sync endpoints require auth and isolate data per user`() {
        mockMvc.get("/api/v1/sync/favorites")
            .andExpect { status { isUnauthorized() } }

        val tokenA = registerAndGetToken("userA", "usera@example.com")
        val tokenB = registerAndGetToken("userB", "userb@example.com")

        val fullSyncPayload = """
            {
              "favorites": [
                {
                  "id": 21,
                  "type": "ANIME",
                  "titre": "One Piece",
                  "statutPersonnel": "En cours",
                  "episodesVus": 1100,
                  "notePersonnelle": 9,
                  "avis": "Chef d'oeuvre"
                }
              ],
              "history": [
                {
                  "animeId": 21,
                  "titre": "One Piece",
                  "type": "ANIME",
                  "estSerie": true,
                  "dateConsultation": 1734450000000
                }
              ],
              "collections": [
                {
                  "nom": "Mes Shonen",
                  "dateCreation": 1734450000000,
                  "items": [
                    {
                      "mediaId": 21,
                      "type": "ANIME",
                      "titre": "One Piece",
                      "estSerie": true
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val syncResult = mockMvc.post("/api/v1/sync/full") {
            header("Authorization", "Bearer $tokenA")
            contentType = MediaType.APPLICATION_JSON
            content = fullSyncPayload
        }.andExpect {
            status { isOk() }
            jsonPath("$.favorites.length()") { value(1) }
            jsonPath("$.favorites[0].titre") { value("One Piece") }
            jsonPath("$.history.length()") { value(1) }
            jsonPath("$.collections.length()") { value(1) }
            jsonPath("$.collections[0].items.length()") { value(1) }
        }.andReturn()

        val collectionId = objectMapper.readTree(syncResult.response.contentAsString)
            .get("collections").get(0).get("id").asLong()

        // User B has empty sync state and cannot delete User A's collection
        mockMvc.get("/api/v1/sync/favorites") {
            header("Authorization", "Bearer $tokenB")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(0) }
        }

        mockMvc.delete("/api/v1/sync/collections/$collectionId") {
            header("Authorization", "Bearer $tokenB")
        }.andExpect {
            status { isNotFound() }
        }

        // User A updates favorite progress (upsert) and deletes it
        mockMvc.put("/api/v1/sync/favorites") {
            header("Authorization", "Bearer $tokenA")
            contentType = MediaType.APPLICATION_JSON
            content = """[{"id":21,"type":"ANIME","titre":"One Piece","episodesVus":1101}]"""
        }.andExpect {
            status { isOk() }
            jsonPath("$[0].episodesVus") { value(1101) }
        }

        mockMvc.delete("/api/v1/sync/favorites/ANIME/21") {
            header("Authorization", "Bearer $tokenA")
        }.andExpect {
            status { isOk() }
            jsonPath("$.deleted") { value(true) }
        }

        val afterDelete = mockMvc.get("/api/v1/sync/favorites") {
            header("Authorization", "Bearer $tokenA")
        }.andExpect {
            status { isOk() }
        }.andReturn()
        assertEquals("[]", afterDelete.response.contentAsString)

        // User A clears history and deletes collection
        val cleared = mockMvc.delete("/api/v1/sync/history") {
            header("Authorization", "Bearer $tokenA")
        }.andExpect {
            status { isOk() }
        }.andReturn()
        assertTrue(objectMapper.readTree(cleared.response.contentAsString).get("deletedCount").asLong() >= 1)

        mockMvc.delete("/api/v1/sync/collections/$collectionId") {
            header("Authorization", "Bearer $tokenA")
        }.andExpect {
            status { isOk() }
            jsonPath("$.deleted") { value(true) }
        }
    }
}
