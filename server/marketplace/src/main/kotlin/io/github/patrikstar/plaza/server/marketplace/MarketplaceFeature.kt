package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * Needs a [Database] from the assembler, [UserDirectory] and [Clock] from `server:auth`, and the [Ledger] from
 * `server:accounts`.
 */
val marketplaceModule: Module = module {
    single<MarketplaceStore> { create(::marketplaceStore) }
    single<ListingsService> { create(::listingsService) }
    single<PhotosService> { create(::photosService) }
}

/** The routes of the marketplace, and the cleaning of photos nobody published. Needs [marketplaceLimit] installed. */
fun Application.marketplaceFeature() {
    val listings = get<ListingsService>()
    val photos = get<PhotosService>()
    routing { marketplaceRoutes(listings, photos) }
    val cleaning = launch { deleteUnusedPhotos(photos) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { cleaning.cancel() }
}

private fun marketplaceStore(database: Database) = MarketplaceStore(database)

private fun listingsService(store: MarketplaceStore, users: UserDirectory, ledger: Ledger, clock: Clock) =
    ListingsService(store, users, ledger, clock)

private fun photosService(store: MarketplaceStore, clock: Clock) = PhotosService(store, clock)
