package io.github.patrikstar.plaza.server.app.storage

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.github.patrikstar.plaza.server.app.DatabaseConfig
import javax.sql.DataSource
import kotlin.time.Duration.Companion.seconds
import org.flywaydb.core.Flyway

/** A pool of connections to PostgreSQL. Throws if the database can't be reached. */
internal fun openDataSource(config: DatabaseConfig): HikariDataSource = HikariDataSource(
    HikariConfig().apply {
        jdbcUrl = config.url
        username = config.user
        password = config.password
        // Less than a client's own timeout, so a lost database is an error response, not a hanging call.
        connectionTimeout = CONNECTION_TIMEOUT.inWholeMilliseconds
    },
)

/**
 * Brings the schema up to date. Migrations are SQL files in `db/migration` of the server module that owns the
 * tables; Flyway finds them all on the classpath and runs each one once, in the order of their versions.
 */
internal fun migrate(dataSource: DataSource) {
    Flyway.configure().dataSource(dataSource).load().migrate()
}

private val CONNECTION_TIMEOUT = 5.seconds
