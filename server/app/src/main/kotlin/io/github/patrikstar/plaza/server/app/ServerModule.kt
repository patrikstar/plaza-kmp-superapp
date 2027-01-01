package io.github.patrikstar.plaza.server.app

import com.zaxxer.hikari.HikariDataSource
import io.github.patrikstar.plaza.server.accounts.accountsModule
import io.github.patrikstar.plaza.server.app.health.DatabaseHealthCheck
import io.github.patrikstar.plaza.server.app.health.HealthCheck
import io.github.patrikstar.plaza.server.app.storage.migrate
import io.github.patrikstar.plaza.server.app.storage.openDataSource
import io.github.patrikstar.plaza.server.auth.AuthConfig
import io.github.patrikstar.plaza.server.auth.authModule
import io.github.patrikstar.plaza.server.chat.chatModule
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.MailConfig
import io.github.patrikstar.plaza.server.delivery.DeliveryConfig
import io.github.patrikstar.plaza.server.delivery.deliveryModule
import io.github.patrikstar.plaza.server.kyc.kycModule
import io.github.patrikstar.plaza.server.loans.loansModule
import io.github.patrikstar.plaza.server.marketplace.marketplaceModule
import io.github.patrikstar.plaza.server.split.splitModule
import io.github.patrikstar.plaza.server.subscriptions.subscriptionsModule
import io.github.patrikstar.plaza.server.tickets.TicketsConfig
import io.github.patrikstar.plaza.server.tickets.ticketsModule
import io.github.patrikstar.plaza.server.transfers.TransfersConfig
import io.github.patrikstar.plaza.server.transfers.transfersModule
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** The server's Koin graph (ADR-007). A new feature module of the server is added here once. */
internal val serverModule: Module = module {
    includes(
        accountsModule,
        authModule,
        chatModule,
        deliveryModule,
        kycModule,
        loansModule,
        marketplaceModule,
        splitModule,
        subscriptionsModule,
        ticketsModule,
        transfersModule,
    )
    single<ServerConfig> { create(::serverConfig) }
    single<MailConfig> { create(::mailConfig) }
    single<AuthConfig> { create(::authConfig) }
    single<TransfersConfig> { create(::transfersConfig) }
    single<DeliveryConfig> { create(::deliveryConfig) }
    single<TicketsConfig> { create(::ticketsConfig) }
    single<LiveConnections>()
    // Closed with Koin when the server stops, so PostgreSQL gets its connections back at once.
    single<HikariDataSource> { create(::dataSource) } onClose { it?.close() }
    single<Database> { create(::database) }
    single<HealthCheck> { create(::databaseHealthCheck) }
}

private fun mailConfig(config: ServerConfig): MailConfig = config.mail

private fun authConfig(config: ServerConfig): AuthConfig = config.auth

private fun transfersConfig(config: ServerConfig): TransfersConfig = config.transfers

private fun deliveryConfig(config: ServerConfig): DeliveryConfig = config.delivery

private fun ticketsConfig(config: ServerConfig): TicketsConfig = config.tickets

private fun dataSource(config: ServerConfig): HikariDataSource = openDataSource(config.database)

/** Migrates before anyone can query: whoever gets a [Database] gets the current schema. */
private fun database(dataSource: HikariDataSource): Database {
    migrate(dataSource)
    return Database.connect(dataSource)
}

private fun databaseHealthCheck(database: Database): HealthCheck = DatabaseHealthCheck(database)
