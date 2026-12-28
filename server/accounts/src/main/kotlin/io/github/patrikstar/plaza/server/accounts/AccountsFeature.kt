package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.server.common.ClosedCardsListener
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.ktor.server.application.Application
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * Needs a [Database] and [LiveConnections] from the assembler, a [Clock] from `server:auth` and [VerifiedIdentities]
 * from `server:kyc`, which gets [FirstAccount] from here. Whoever moves money gets the [Ledger]; [UnsettledMoney] comes
 * from `server:transfers`, and the [ClosedCardsListener] from `server:subscriptions`.
 */
val accountsModule: Module = module {
    single<AccountsStore> { create(::accountsStore) }
    single<AccountsService> { create(::accountsService) }
    single<FirstAccount> { create(::firstAccount) }
    single<Ledger> { create(::ledger) }
}

/** The routes of accounts and cards. */
fun Application.accountsFeature() {
    val service = get<AccountsService>()
    routing { accountsRoutes(service) }
}

private fun accountsStore(database: Database) = AccountsStore(database)

private fun accountsService(
    store: AccountsStore,
    identities: VerifiedIdentities,
    unsettled: UnsettledMoney,
    closedCards: ClosedCardsListener,
    live: LiveConnections,
    clock: Clock,
) = AccountsService(store, identities, unsettled, closedCards, live, clock, SecureRandom())

private fun firstAccount(service: AccountsService) = FirstAccount(service::openFirstAccount)

private fun ledger(live: LiveConnections, clock: Clock): Ledger = AccountsLedger(live, clock)
