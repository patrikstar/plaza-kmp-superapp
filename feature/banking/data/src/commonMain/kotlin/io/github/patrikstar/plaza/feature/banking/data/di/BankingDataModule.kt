package io.github.patrikstar.plaza.feature.banking.data.di

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.banking.data.BankingBackground
import io.github.patrikstar.plaza.feature.banking.data.BankingServer
import io.github.patrikstar.plaza.feature.banking.data.BankingSync
import io.github.patrikstar.plaza.feature.banking.data.KtorBankingServer
import io.github.patrikstar.plaza.feature.banking.data.PaymentDelivery
import io.github.patrikstar.plaza.feature.banking.data.RoomBankingRepository
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `BankingDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth, and a `CompletedPaymentHandler` from the app graph (ADR-030). One
 * repository is also Budget's `CardPaymentsSource` (ADR-029) and Chat's `ReferencedPaymentsSource` (ADR-031).
 * [BankingBackground] starts with the app: money that arrives shows without opening Banking.
 */
public val bankingDataModule: Module = module {
    single<BankingServer> { create(::bankingServer) }
    single<BankingSync>()
    single<RoomBankingRepository> { create(::roomBankingRepository) } binds
        arrayOf(BankingRepository::class, CardPaymentsSource::class, ReferencedPaymentsSource::class)
    single<BankingBackground>(createdAtStart = true) { create(::bankingBackground) }
}

private fun bankingServer(client: ServerClient, live: LiveConnection): BankingServer = KtorBankingServer(client, live)

/** The device's time zone is read on every use: it changes when the user travels. */
private fun roomBankingRepository(dao: BankingDao, server: BankingServer, sync: BankingSync): RoomBankingRepository =
    RoomBankingRepository(dao, server, sync, timeZone = { TimeZoneContext.System.currentTimeZone() })

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun bankingBackground(
    currentUser: CurrentUser,
    sync: BankingSync,
    dao: BankingDao,
    handler: CompletedPaymentHandler,
): BankingBackground = BankingBackground(currentUser, sync, PaymentDelivery(dao, handler))
    .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
