package io.github.patrikstar.plaza.server.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.seconds

class ServerConfigTest {

    @Test
    fun anEmptyEnvironmentIsTheLocalSetup() {
        val config = ServerConfig.from(emptyMap())

        assertEquals("127.0.0.1", config.host)
        assertEquals(8080, config.port)
        assertEquals("jdbc:postgresql://localhost:5432/plaza", config.database.url)
        assertEquals(1025, config.mail.port)
    }

    @Test
    fun environmentVariablesReplaceTheDefaults() {
        val config = ServerConfig.from(
            mapOf(
                "PLAZA_HOST" to "0.0.0.0",
                "PLAZA_PORT" to "9000",
                "PLAZA_DB_URL" to "jdbc:postgresql://db/other",
                "PLAZA_DB_USER" to "user",
                "PLAZA_DB_PASSWORD" to "secret",
            ),
        )

        assertEquals("0.0.0.0", config.host)
        assertEquals(9000, config.port)
        assertEquals("jdbc:postgresql://db/other", config.database.url)
        assertEquals("user", config.database.user)
        assertEquals("secret", config.database.password)
    }

    @Test
    fun aServerWithoutATokenSecretMakesUpItsOwn() {
        assertNotEquals(
            ServerConfig.from(emptyMap()).auth.tokenSecret,
            ServerConfig.from(emptyMap()).auth.tokenSecret,
        )
    }

    @Test
    fun aShortTokenSecretIsRefused() {
        assertFailsWith<IllegalArgumentException> { ServerConfig.from(mapOf("PLAZA_TOKEN_SECRET" to "short")) }
    }

    @Test
    fun parcelsCanBeFasterOrSlower() {
        assertEquals(40.seconds, ServerConfig.from(emptyMap()).delivery.stepTime)
        assertEquals(
            5.seconds,
            ServerConfig.from(mapOf("PLAZA_DELIVERY_STEP_SECONDS" to "5")).delivery.stepTime,
        )
        listOf("0", "-1", "soon").forEach { time ->
            assertFailsWith<IllegalArgumentException> {
                ServerConfig.from(mapOf("PLAZA_DELIVERY_STEP_SECONDS" to time))
            }
        }
    }

    @Test
    fun passengersCanBeFasterOrSlower() {
        assertEquals(4.seconds, ServerConfig.from(emptyMap()).tickets.stepTime)
        assertEquals(1.seconds, ServerConfig.from(mapOf("PLAZA_TICKETS_STEP_SECONDS" to "1")).tickets.stepTime)
        assertFailsWith<IllegalArgumentException> { ServerConfig.from(mapOf("PLAZA_TICKETS_STEP_SECONDS" to "0")) }
    }

    @Test
    fun aWrongPortIsNamedInTheError() {
        listOf("http", "0", "70000").forEach { port ->
            val error = assertFailsWith<IllegalArgumentException> { ServerConfig.from(mapOf("PLAZA_PORT" to port)) }
            assertEquals("PLAZA_PORT must be a port number, got '$port'", error.message)
        }
    }
}
