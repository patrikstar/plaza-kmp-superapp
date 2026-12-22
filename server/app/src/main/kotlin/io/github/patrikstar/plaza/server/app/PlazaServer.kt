package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.server.app.health.HealthCheck
import io.github.patrikstar.plaza.server.app.health.healthRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import org.koin.ktor.ext.get
import org.koin.ktor.plugin.Koin
import org.koin.logger.slf4jLogger

/** The whole server. Doesn't start without its database: a server that can't answer anything must not look alive. */
internal fun Application.plazaServer() {
    install(Koin) {
        slf4jLogger()
        modules(serverModule)
    }
    configureServer()
}

/** Everything after the Koin graph is loaded; tests load [serverModule] with their own [ServerConfig]. */
internal fun Application.configureServer() {
    install(CallLogging)
    install(ContentNegotiation) { json() }

    val healthCheck = get<HealthCheck>()
    routing {
        healthRoutes(healthCheck)
    }
}
