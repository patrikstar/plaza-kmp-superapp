package io.github.patrikstar.plaza.feature.marketplace.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.marketplace.data.KtorMarketplaceServer
import io.github.patrikstar.plaza.feature.marketplace.data.MarketplaceServer
import io.github.patrikstar.plaza.feature.marketplace.data.PhotoUrls
import io.github.patrikstar.plaza.feature.marketplace.data.ServerMarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.database.MarketplaceDao
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `MarketplaceDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient` and
 * `CurrentUser` from Auth, and `ServerAddress` from the assembler.
 */
public val marketplaceDataModule: Module = module {
    single<MarketplaceServer> { create(::marketplaceServer) }
    single<MarketplaceRepository> { create(::marketplaceRepository) }
}

private fun marketplaceServer(client: ServerClient): MarketplaceServer = KtorMarketplaceServer(client)

private fun marketplaceRepository(
    server: MarketplaceServer,
    dao: MarketplaceDao,
    transactions: DatabaseTransactions,
    currentUser: CurrentUser,
    address: ServerAddress,
): MarketplaceRepository = ServerMarketplaceRepository(
    server = server,
    dao = dao,
    transactions = transactions,
    currentUser = currentUser,
    photos = PhotoUrls(address),
    timeZone = { TimeZoneContext.System.currentTimeZone() },
)
