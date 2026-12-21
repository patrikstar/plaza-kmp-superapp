package io.github.patrikstar.plaza.server.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ServerConfigTest {

    @Test
    fun anEmptyEnvironmentIsTheLocalSetup() {
        val config = ServerConfig.from(emptyMap())

        assertEquals("127.0.0.1", config.host)
        assertEquals(8080, config.port)
        assertEquals("jdbc:postgresql://localhost:5432/plaza", config.database.url)
        assertEquals(1025, config.mail.port)
        assertTrue(config.auth.addDemoAccount)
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
    fun theDemoAccountCanBeTurnedOff() {
        assertFalse(ServerConfig.from(mapOf("PLAZA_DEMO_ACCOUNT" to "false")).auth.addDemoAccount)
    }

    @Test
    fun aWrongPortIsNamedInTheError() {
        listOf("http", "0", "70000").forEach { port ->
            val error = assertFailsWith<IllegalArgumentException> { ServerConfig.from(mapOf("PLAZA_PORT" to port)) }
            assertEquals("PLAZA_PORT must be a port number, got '$port'", error.message)
        }
    }
}
