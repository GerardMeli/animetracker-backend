package gerard.meli.animetracker.backend

import gerard.meli.animetracker.backend.config.ProviderProperties
import gerard.meli.animetracker.backend.service.ProxyService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GatewayControllerTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var proxyService: ProxyService

    @Test
    fun `providers endpoint lists all configured providers`() {
        mockMvc.get("/api/v1/providers")
            .andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(10) }
                jsonPath("$[0].name") { exists() }
                jsonPath("$[0].rateLimitPerSecond") { exists() }
            }
    }

    @Test
    fun `unknown provider returns 404`() {
        mockMvc.get("/api/v1/unknown-provider/test")
            .andExpect {
                status { isNotFound() }
                jsonPath("$.error") { value("Unknown provider") }
            }
    }

    @Test
    fun `cache stats and eviction endpoints work`() {
        mockMvc.get("/api/v1/cache/stats")
            .andExpect {
                status { isOk() }
                jsonPath("$[0].provider") { exists() }
            }

        mockMvc.delete("/api/v1/cache/jikan")
            .andExpect {
                status { isOk() }
                jsonPath("$.provider") { value("jikan") }
            }

        mockMvc.delete("/api/v1/cache/unknown")
            .andExpect {
                status { isNotFound() }
                jsonPath("$.error") { value("Unknown provider") }
            }

        mockMvc.delete("/api/v1/cache")
            .andExpect {
                status { isOk() }
                jsonPath("$.evictedCaches") { exists() }
            }
    }

    @Test
    fun `buildTargetUri injects server api key overrides client param and encodes query`() {
        val config = ProviderProperties(
            baseUrl = "https://api.themoviedb.org/3",
            apiKeyParam = "api_key",
            apiKey = "server-secret"
        )
        val request = MockHttpServletRequest("GET", "/api/v1/tmdb/search/movie").apply {
            addParameter("language", "fr-FR")
            addParameter("query", "one piece")
            addParameter("api_key", "client-fake-key")
        }

        val uri = proxyService.buildTargetUri(config, "/search/movie", request)
        val uriString = uri.toString()

        assertTrue(uriString.startsWith("https://api.themoviedb.org/3/search/movie?"))
        assertTrue(uriString.contains("language=fr-FR"))
        assertTrue(uriString.contains("query=one%20piece"))
        assertTrue(uriString.contains("api_key=server-secret"))
        assertEquals(-1, uriString.indexOf("client-fake-key"))

        val redacted = proxyService.redactUri(uri, config)
        assertFalse(redacted.contains("server-secret"))
        assertTrue(redacted.contains("api_key=***"))
    }
}
