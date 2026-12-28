package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.server.common.ClosedCardsListener
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs a [Database] and [LiveConnections] from the assembler, a [Clock] from `server:auth` and the [Ledger] from
 * `server:accounts`, which gets the [ClosedCardsListener] from here.
 */
val subscriptionsModule: Module = module {
    single<SubscriptionsStore> { create(::subscriptionsStore) }
    single<SubscriptionsService>()
    single<CardCharges>()
    single<PayingCardsClosed>() bind ClosedCardsListener::class
}

/** The routes of subscriptions, and the payments from cards. */
fun Application.subscriptionsFeature() {
    val subscriptions = get<SubscriptionsService>()
    val charges = get<CardCharges>()
    routing { subscriptionsRoutes(subscriptions) }
    val work = launch { chargeCards(charges) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun subscriptionsStore(database: Database) = SubscriptionsStore(database)
