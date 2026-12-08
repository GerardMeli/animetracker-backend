package gerard.meli.animetracker.backend

import gerard.meli.animetracker.backend.config.GatewayProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication

@SpringBootApplication
@EnableConfigurationProperties(GatewayProperties::class)
class AnimeTrackerBackendApplication

fun main(args: Array<String>) {
    runApplication<AnimeTrackerBackendApplication>(*args)
}
