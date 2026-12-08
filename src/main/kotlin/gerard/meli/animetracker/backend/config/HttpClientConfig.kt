package gerard.meli.animetracker.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

@Configuration
class HttpClientConfig(
    private val properties: GatewayProperties
) {

    @Bean
    fun proxyRestClient(): RestClient {
        val httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(properties.http.connectTimeoutMs))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()

        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply {
            setReadTimeout(Duration.ofMillis(properties.http.readTimeoutMs))
        }

        return RestClient.builder()
            .requestFactory(requestFactory)
            .build()
    }
}
