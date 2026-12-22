package io.github.patrikstar.plaza.server.app.health

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthRoutesTest {

    @Test
    fun aHealthyServerAnswers200() = testApplication {
        healthServer { true }

        val response = client.get("/health")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("""{"status":"up"}""", response.bodyAsText())
    }

    @Test
    fun anUnhealthyServerAnswers503() = testApplication {
        healthServer { false }

        val response = client.get("/health")

        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        assertEquals("""{"status":"down"}""", response.bodyAsText())
    }

    private fun ApplicationTestBuilder.healthServer(healthCheck: HealthCheck) {
        install(ContentNegotiation) { json() }
        routing { healthRoutes(healthCheck) }
    }
}
