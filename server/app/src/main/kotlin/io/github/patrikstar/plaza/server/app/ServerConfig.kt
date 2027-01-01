package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.server.auth.AuthConfig
import io.github.patrikstar.plaza.server.common.MailConfig
import io.github.patrikstar.plaza.server.delivery.DeliveryConfig
import io.github.patrikstar.plaza.server.tickets.TicketsConfig
import io.github.patrikstar.plaza.server.transfers.TransfersConfig
import java.security.SecureRandom
import java.util.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Everything that differs between a laptop and a deployed server; the code is the same (ADR-032). Read from
 * environment variables, with defaults that match `compose.yaml`, so a local run needs no setup.
 *
 * @property host the network interface to listen on: only this machine by default, all of them in a container.
 */
internal class ServerConfig(
    val host: String,
    val port: Int,
    val database: DatabaseConfig,
    val mail: MailConfig,
    val auth: AuthConfig,
    val transfers: TransfersConfig,
    val delivery: DeliveryConfig,
    val tickets: TicketsConfig,
) {
    companion object {
        fun from(environment: Map<String, String>): ServerConfig = ServerConfig(
            host = environment["PLAZA_HOST"] ?: "127.0.0.1",
            port = environment.port("PLAZA_PORT", default = 8080),
            database = DatabaseConfig(
                url = environment["PLAZA_DB_URL"] ?: "jdbc:postgresql://localhost:5432/plaza",
                user = environment["PLAZA_DB_USER"] ?: "plaza",
                password = environment["PLAZA_DB_PASSWORD"] ?: "plaza",
            ),
            mail = MailConfig(
                host = environment["PLAZA_SMTP_HOST"] ?: "localhost",
                port = environment.port("PLAZA_SMTP_PORT", default = 1025),
                from = environment["PLAZA_MAIL_FROM"] ?: "Plaza <no-reply@plaza.dev>",
                user = environment["PLAZA_SMTP_USER"],
                password = environment["PLAZA_SMTP_PASSWORD"],
            ),
            auth = AuthConfig(tokenSecret = environment["PLAZA_TOKEN_SECRET"] ?: randomSecret()),
            transfers = TransfersConfig(ratesUrl = environment["PLAZA_RATES_URL"] ?: "https://api.frankfurter.dev"),
            delivery = DeliveryConfig(stepTime = environment.seconds("PLAZA_DELIVERY_STEP_SECONDS", default = 40)),
            tickets = TicketsConfig(stepTime = environment.seconds("PLAZA_TICKETS_STEP_SECONDS", default = 4)),
        )

        private fun Map<String, String>.port(variable: String, default: Int): Int {
            val value = this[variable] ?: return default
            return requireNotNull(value.toIntOrNull()?.takeIf { it in PORTS }) {
                "$variable must be a port number, got '$value'"
            }
        }

        private fun Map<String, String>.seconds(variable: String, default: Int): Duration {
            val value = this[variable] ?: return default.seconds
            return requireNotNull(value.toIntOrNull()?.takeIf { it > 0 }) {
                "$variable must be a number of seconds, got '$value'"
            }.seconds
        }

        /**
         * Without a secret of its own the server makes one up at every start, rather than use one that anybody can
         * read in this repository. A restart then only makes the apps refresh their access tokens.
         */
        private fun randomSecret(): String =
            Base64.getEncoder().encodeToString(ByteArray(SECRET_BYTES).also(SecureRandom()::nextBytes))

        private const val SECRET_BYTES = 32
        private val PORTS = 1..65_535
    }
}

internal class DatabaseConfig(val url: String, val user: String, val password: String)

internal fun serverConfig(): ServerConfig = ServerConfig.from(System.getenv())
