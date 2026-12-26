package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.server.common.DeliveryService
import io.github.patrikstar.plaza.server.common.HeldPaymentListener
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.ParcelListener
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs a [Database] and [LiveConnections] from the assembler, [UserDirectory] and [Clock] from `server:auth`, the [Ledger]
 * from `server:accounts`, [HeldPayments] from `server:transfers`, which gets its [HeldPaymentListener] from here, and the
 * [DeliveryService], which gets its [ParcelListener].
 */
val marketplaceModule: Module = module {
    single<MarketplaceStore> { create(::marketplaceStore) }
    single<ListingsService> { create(::listingsService) }
    single<PhotosService> { create(::photosService) }
    single<OrdersService>() binds arrayOf(HeldPaymentListener::class, ParcelListener::class)
}

/** The routes of the marketplace, the deadlines of orders, and the cleaning of photos nobody published. Needs [marketplaceLimit] installed. */
fun Application.marketplaceFeature() {
    val listings = get<ListingsService>()
    val photos = get<PhotosService>()
    val orders = get<OrdersService>()
    routing { marketplaceRoutes(listings, photos, orders) }
    val work = launch {
        launch { deleteUnusedPhotos(photos) }
        launch { endOverdueOrders(orders) }
    }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun marketplaceStore(database: Database) = MarketplaceStore(database)

private fun listingsService(store: MarketplaceStore, users: UserDirectory, ledger: Ledger, clock: Clock) =
    ListingsService(store, users, ledger, clock)

private fun photosService(store: MarketplaceStore, clock: Clock) = PhotosService(store, clock)
