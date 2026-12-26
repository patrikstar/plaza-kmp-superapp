package io.github.patrikstar.plaza.feature.marketplace.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.marketplace.data.KtorMarketplaceServer
import io.github.patrikstar.plaza.feature.marketplace.data.MarketplaceBackground
import io.github.patrikstar.plaza.feature.marketplace.data.MarketplaceServer
import io.github.patrikstar.plaza.feature.marketplace.data.PhotoUrls
import io.github.patrikstar.plaza.feature.marketplace.data.ServerMarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.database.MarketplaceDao
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `MarketplaceDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth, and `ServerAddress` from the assembler. [MarketplaceBackground] starts with
 * the app: an order shows what the other person did without opening the marketplace.
 */
public val marketplaceDataModule: Module = module {
    single<MarketplaceServer> { create(::marketplaceServer) }
    single<ServerMarketplaceRepository> { create(::marketplaceRepository) } bind MarketplaceRepository::class
    single<MarketplaceBackground>(createdAtStart = true) { create(::marketplaceBackground) }
}

private fun marketplaceServer(client: ServerClient, live: LiveConnection): MarketplaceServer =
    KtorMarketplaceServer(client, live)

private fun marketplaceRepository(
    server: MarketplaceServer,
    dao: MarketplaceDao,
    transactions: DatabaseTransactions,
    currentUser: CurrentUser,
    address: ServerAddress,
): ServerMarketplaceRepository = ServerMarketplaceRepository(
    server = server,
    dao = dao,
    transactions = transactions,
    currentUser = currentUser,
    photos = PhotoUrls(address),
    timeZone = { TimeZoneContext.System.currentTimeZone() },
)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun marketplaceBackground(
    currentUser: CurrentUser,
    repository: ServerMarketplaceRepository,
): MarketplaceBackground = MarketplaceBackground(currentUser, repository)
    .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
