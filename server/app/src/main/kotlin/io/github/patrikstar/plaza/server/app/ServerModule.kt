package io.github.patrikstar.plaza.server.app

import com.zaxxer.hikari.HikariDataSource
import io.github.patrikstar.plaza.server.app.health.DatabaseHealthCheck
import io.github.patrikstar.plaza.server.app.health.HealthCheck
import io.github.patrikstar.plaza.server.app.storage.migrate
import io.github.patrikstar.plaza.server.app.storage.openDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.plugin.module.dsl.create

/** The server's Koin graph (ADR-007). A new feature module of the server is added here once. */
internal val serverModule: Module = module {
    single<ServerConfig> { create(::serverConfig) }
    // Closed with Koin when the server stops, so PostgreSQL gets its connections back at once.
    single<HikariDataSource> { create(::dataSource) } onClose { it?.close() }
    single<Database> { create(::database) }
    single<HealthCheck> { create(::databaseHealthCheck) }
}

private fun dataSource(config: ServerConfig): HikariDataSource = openDataSource(config.database)

/** Migrates before anyone can query: whoever gets a [Database] gets the current schema. */
private fun database(dataSource: HikariDataSource): Database {
    migrate(dataSource)
    return Database.connect(dataSource)
}

private fun databaseHealthCheck(database: Database): HealthCheck = DatabaseHealthCheck(database)
