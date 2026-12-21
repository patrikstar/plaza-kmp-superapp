package io.github.patrikstar.plaza.server.app

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import org.testcontainers.postgresql.PostgreSQLContainer

/** The real server on a real PostgreSQL. Needs Docker. */
class PlazaServerTest {

    @Test
    fun theServerStartsOnAnEmptyDatabase() = withPostgres { postgres ->
        testApplication {
            serverOn(postgres)

            assertEquals(HttpStatusCode.OK, client.get("/health").status)
        }
    }

    @Test
    fun aDatabaseLostAfterTheStartIsReported() = withPostgres { postgres ->
        testApplication {
            serverOn(postgres)
            client.get("/health")

            postgres.stop()

            assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/health").status)
        }
    }

    private fun withPostgres(test: (PostgreSQLContainer) -> Unit) {
        PostgreSQLContainer(POSTGRES_IMAGE).use { postgres ->
            postgres.start()
            test(postgres)
        }
    }

    private fun ApplicationTestBuilder.serverOn(postgres: PostgreSQLContainer) {
        val config = ServerConfig.from(
            mapOf(
                "PLAZA_DB_URL" to postgres.jdbcUrl,
                "PLAZA_DB_USER" to postgres.username,
                "PLAZA_DB_PASSWORD" to postgres.password,
            ),
        )
        application {
            install(Koin) { modules(serverModule, module { single<ServerConfig> { config } }) }
            configureServer()
        }
    }

    private companion object {
        /** The same version as in `compose.yaml`. */
        const val POSTGRES_IMAGE = "postgres:18.7-alpine"
    }
}
