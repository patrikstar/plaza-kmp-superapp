package io.github.patrikstar.plaza.server.app.health

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable

@Serializable
internal data class HealthResponse(val status: String)

/** `GET /health` for people and for hosting platforms, which look only at the HTTP status: 200 or 503. */
internal fun Route.healthRoutes(healthCheck: HealthCheck) {
    get("/health") {
        if (healthCheck.isHealthy()) {
            call.respond(HealthResponse(status = "up"))
        } else {
            call.respond(HttpStatusCode.ServiceUnavailable, HealthResponse(status = "down"))
        }
    }
}
