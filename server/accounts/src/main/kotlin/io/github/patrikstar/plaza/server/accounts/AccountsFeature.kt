package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.server.common.ClosedCardsListener
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs a [Database] and [LiveConnections] from the assembler, a [Clock] from `server:auth` and [VerifiedIdentities]
 * from `server:kyc`, which gets [FirstAccount] from here. Whoever moves money gets the [Ledger]; [UnsettledMoney] comes
 * from `server:transfers`, [OpenLoans] from `server:loans`, and the [ClosedCardsListener] from `server:subscriptions`.
 */
val accountsModule: Module = module {
    single<AccountsStore> { create(::accountsStore) }
    single<AccountsService> { create(::accountsService) }
    single<InterestPayments>()
    single<FirstAccount> { create(::firstAccount) }
    single<Ledger> { create(::ledger) }
}

/** The routes of accounts and cards, and the interest of savings. */
fun Application.accountsFeature() {
    val service = get<AccountsService>()
    val interest = get<InterestPayments>()
    routing { accountsRoutes(service) }
    val work = launch { payInterest(interest) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun accountsStore(database: Database) = AccountsStore(database)

private fun accountsService(
    store: AccountsStore,
    identities: VerifiedIdentities,
    unsettled: UnsettledMoney,
    loans: OpenLoans,
    closedCards: ClosedCardsListener,
    live: LiveConnections,
    clock: Clock,
) = AccountsService(store, identities, unsettled, loans, closedCards, live, clock, SecureRandom())

private fun firstAccount(service: AccountsService) = FirstAccount(service::openFirstAccount)

private fun ledger(live: LiveConnections, clock: Clock): Ledger = AccountsLedger(live, clock, SecureRandom())
