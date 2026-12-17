package gerard.meli.animetracker.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@SpringBootTest(
    properties = [
        "gateway.security.enabled=true",
        "gateway.security.api-key=test-secret-key"
    ]
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiKeyAuthFilterTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Test
    fun `rejects api request without X-App-Key`() {
        mockMvc.get("/api/v1/providers")
            .andExpect {
                status { isUnauthorized() }
                jsonPath("$.error") { value("Unauthorized") }
            }
    }

    @Test
    fun `rejects api request with invalid X-App-Key`() {
        mockMvc.get("/api/v1/providers") {
            header("X-App-Key", "wrong-key")
        }.andExpect {
            status { isUnauthorized() }
        }
    }

    @Test
    fun `allows api request with valid X-App-Key`() {
        mockMvc.get("/api/v1/providers") {
            header("X-App-Key", "test-secret-key")
        }.andExpect {
            status { isOk() }
        }
    }

    @Test
    fun `actuator health does not require X-App-Key`() {
        mockMvc.get("/actuator/health")
            .andExpect {
                status { isOk() }
            }
    }
}
