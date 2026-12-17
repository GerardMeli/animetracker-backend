package gerard.meli.animetracker.backend

import gerard.meli.animetracker.backend.config.GatewayProperties
import gerard.meli.animetracker.backend.config.ProviderProperties
import gerard.meli.animetracker.backend.config.RetryProperties
import gerard.meli.animetracker.backend.service.GatewayCacheService
import gerard.meli.animetracker.backend.service.ProviderRateLimiter
import gerard.meli.animetracker.backend.service.ProxyService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient

class ProxyServiceTest {

    private lateinit var mockServer: MockRestServiceServer
    private lateinit var proxyService: ProxyService
    private lateinit var cacheService: GatewayCacheService

    @BeforeEach
    fun setUp() {
        val properties = GatewayProperties().apply {
            retry = RetryProperties().apply {
                maxRetries = 2
                initialBackoffMs = 10
                maxBackoffMs = 50
            }
            providers = mapOf(
                "jikan" to ProviderProperties(
                    baseUrl = "https://api.jikan.moe/v4",
                    cacheTtlSeconds = 300
                ),
                "anilist" to ProviderProperties(
                    baseUrl = "https://graphql.anilist.co",
                    cacheTtlSeconds = 300
                ),
                "header-api" to ProviderProperties(
                    baseUrl = "https://example.com/api",
                    apiKeyHeader = "X-Custom-Key",
                    apiKey = "header-secret",
                    cacheTtlSeconds = 0
                )
            )
        }

        val builder = RestClient.builder()
        mockServer = MockRestServiceServer.bindTo(builder).build()
        cacheService = GatewayCacheService(properties)
        val rateLimiter = ProviderRateLimiter(properties)
        proxyService = ProxyService(properties, builder.build(), cacheService, rateLimiter)
    }

    @Test
    fun `forwards GET request and serves subsequent identical request from cache`() {
        mockServer.expect(requestTo("https://api.jikan.moe/v4/top/anime"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("""{"data":[]}""", MediaType.APPLICATION_JSON))

        val req = MockHttpServletRequest("GET", "/api/v1/jikan/top/anime")

        val first = proxyService.forward("jikan", "/top/anime", req, null)
        assertEquals(HttpStatus.OK, first.statusCode)
        assertEquals("MISS", first.headers.getFirst("X-Gateway-Cache"))
        assertEquals("""{"data":[]}""", String(first.body!!))

        val second = proxyService.forward("jikan", "/top/anime", req, null)
        assertEquals(HttpStatus.OK, second.statusCode)
        assertEquals("HIT", second.headers.getFirst("X-Gateway-Cache"))
        assertEquals("""{"data":[]}""", String(second.body!!))

        mockServer.verify()
        val jikanStats = cacheService.stats().first { it.provider == "jikan" }
        assertEquals(1L, jikanStats.hitCount)
        assertEquals(1L, jikanStats.missCount)
    }

    @Test
    fun `retries transient 429 response and succeeds`() {
        mockServer.expect(requestTo("https://api.jikan.moe/v4/anime/1"))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS))
        mockServer.expect(requestTo("https://api.jikan.moe/v4/anime/1"))
            .andRespond(withSuccess("""{"data":{"mal_id":1}}""", MediaType.APPLICATION_JSON))

        val req = MockHttpServletRequest("GET", "/api/v1/jikan/anime/1")
        val response = proxyService.forward("jikan", "/anime/1", req, null)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("MISS", response.headers.getFirst("X-Gateway-Cache"))
        mockServer.verify()
    }

    @Test
    fun `caches anilist GraphQL POST requests`() {
        val body = """{"query":"{ Page { media { id } } }"}""".toByteArray()
        mockServer.expect(requestTo("https://graphql.anilist.co"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess("""{"data":{"Page":{"media":[]}}}""", MediaType.APPLICATION_JSON))

        val req = MockHttpServletRequest("POST", "/api/v1/anilist").apply {
            contentType = MediaType.APPLICATION_JSON_VALUE
        }

        val first = proxyService.forward("anilist", "", req, body)
        val second = proxyService.forward("anilist", "", req, body)

        assertEquals("MISS", first.headers.getFirst("X-Gateway-Cache"))
        assertEquals("HIT", second.headers.getFirst("X-Gateway-Cache"))
        mockServer.verify()
    }

    @Test
    fun `injects header api key when apiKeyHeader is configured`() {
        mockServer.expect(requestTo("https://example.com/api/items"))
            .andExpect(header("X-Custom-Key", "header-secret"))
            .andRespond(withSuccess("""{"ok":true}""", MediaType.APPLICATION_JSON))

        val req = MockHttpServletRequest("GET", "/api/v1/header-api/items")
        val response = proxyService.forward("header-api", "/items", req, null)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("BYPASS", response.headers.getFirst("X-Gateway-Cache"))
        mockServer.verify()
    }
}
