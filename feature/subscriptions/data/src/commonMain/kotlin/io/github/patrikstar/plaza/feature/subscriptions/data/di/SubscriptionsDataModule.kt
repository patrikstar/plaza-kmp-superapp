package io.github.patrikstar.plaza.feature.subscriptions.data.di

import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.subscriptions.data.KtorSubscriptionsServer
import io.github.patrikstar.plaza.feature.subscriptions.data.ServerSubscriptionsRepository
import io.github.patrikstar.plaza.feature.subscriptions.data.SubscriptionsBackground
import io.github.patrikstar.plaza.feature.subscriptions.data.SubscriptionsServer
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionsDao
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `SubscriptionsDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth, and `Today` from the app graph. [SubscriptionsBackground] starts with the app:
 * the number on the main screen needs the list before anybody opens it.
 */
public val subscriptionsDataModule: Module = module {
    single<SubscriptionsServer> { create(::subscriptionsServer) }
    single<ServerSubscriptionsRepository> { create(::subscriptionsRepository) } bind SubscriptionsRepository::class
    single<SubscriptionsBackground>(createdAtStart = true) { create(::subscriptionsBackground) }
}

private fun subscriptionsServer(client: ServerClient, live: LiveConnection): SubscriptionsServer =
    KtorSubscriptionsServer(client, live)

private fun subscriptionsRepository(
    server: SubscriptionsServer,
    dao: SubscriptionsDao,
    transactions: DatabaseTransactions,
    currentUser: CurrentUser,
    today: Today,
): ServerSubscriptionsRepository = ServerSubscriptionsRepository(
    server = server,
    dao = dao,
    transactions = transactions,
    currentUser = currentUser,
    today = today,
    timeZone = { TimeZoneContext.System.currentTimeZone() },
)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun subscriptionsBackground(
    currentUser: CurrentUser,
    repository: ServerSubscriptionsRepository,
): SubscriptionsBackground = SubscriptionsBackground(currentUser, repository)
    .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
