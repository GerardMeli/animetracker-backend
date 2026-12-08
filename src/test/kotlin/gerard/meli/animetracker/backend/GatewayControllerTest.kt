package gerard.meli.animetracker.backend

import gerard.meli.animetracker.backend.config.ProviderProperties
import gerard.meli.animetracker.backend.service.ProxyService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@SpringBootTest
@AutoConfigureMockMvc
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
    fun `buildTargetUri injects server api key and overrides client param`() {
        val config = ProviderProperties(
            baseUrl = "https://api.themoviedb.org/3",
            apiKeyParam = "api_key",
            apiKey = "server-secret"
        )
        val request = MockHttpServletRequest("GET", "/api/v1/tmdb/movie/popular").apply {
            addParameter("language", "fr-FR")
            addParameter("api_key", "client-fake-key")
        }

        val uri = proxyService.buildTargetUri(config, "/movie/popular", request).toString()

        assertTrue(uri.startsWith("https://api.themoviedb.org/3/movie/popular?"))
        assertTrue(uri.contains("language=fr-FR"))
        assertTrue(uri.contains("api_key=server-secret"))
        assertEquals(-1, uri.indexOf("client-fake-key"))
    }
}
