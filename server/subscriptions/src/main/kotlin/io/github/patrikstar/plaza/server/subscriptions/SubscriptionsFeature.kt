package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.server.common.LiveConnections
import io.ktor.server.application.Application
import io.ktor.server.routing.routing
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** Needs a [Database] and [LiveConnections] from the assembler. */
val subscriptionsModule: Module = module {
    single<SubscriptionsStore> { create(::subscriptionsStore) }
    single<SubscriptionsService> { create(::subscriptionsService) }
}

/** The routes of subscriptions. */
fun Application.subscriptionsFeature() {
    val subscriptions = get<SubscriptionsService>()
    routing { subscriptionsRoutes(subscriptions) }
}

private fun subscriptionsStore(database: Database) = SubscriptionsStore(database)

private fun subscriptionsService(store: SubscriptionsStore, live: LiveConnections) = SubscriptionsService(store, live)
