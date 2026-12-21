package io.github.patrikstar.plaza.server.app

/**
 * Everything that differs between a laptop and a deployed server; the code is the same (ADR-032). Read from
 * environment variables, with defaults that match `compose.yaml`, so a local run needs no setup.
 *
 * @property host the network interface to listen on: only this machine by default, all of them in a container.
 */
internal data class ServerConfig(
    val host: String,
    val port: Int,
    val database: DatabaseConfig,
) {
    companion object {
        fun from(environment: Map<String, String>): ServerConfig = ServerConfig(
            host = environment["PLAZA_HOST"] ?: "127.0.0.1",
            port = environment["PLAZA_PORT"]?.let(::parsePort) ?: DEFAULT_PORT,
            database = DatabaseConfig(
                url = environment["PLAZA_DB_URL"] ?: "jdbc:postgresql://localhost:5432/plaza",
                user = environment["PLAZA_DB_USER"] ?: "plaza",
                password = environment["PLAZA_DB_PASSWORD"] ?: "plaza",
            ),
        )

        private fun parsePort(value: String): Int = requireNotNull(value.toIntOrNull()?.takeIf { it in PORTS }) {
            "PLAZA_PORT must be a port number, got '$value'"
        }

        private const val DEFAULT_PORT = 8080
        private val PORTS = 1..65_535
    }
}

internal class DatabaseConfig(val url: String, val user: String, val password: String)

internal fun serverConfig(): ServerConfig = ServerConfig.from(System.getenv())
