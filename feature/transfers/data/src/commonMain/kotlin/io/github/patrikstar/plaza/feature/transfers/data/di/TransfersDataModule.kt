package io.github.patrikstar.plaza.feature.transfers.data.di

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.feature.transfers.data.KtorTransfersServer
import io.github.patrikstar.plaza.feature.transfers.data.PaymentDelivery
import io.github.patrikstar.plaza.feature.transfers.data.RoomTransfersRepository
import io.github.patrikstar.plaza.feature.transfers.data.TransfersBackground
import io.github.patrikstar.plaza.feature.transfers.data.TransfersServer
import io.github.patrikstar.plaza.feature.transfers.data.TransfersSync
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersRepository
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
 * Needs `TransfersDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth, `AccountsSource` from Accounts, and a `CompletedPaymentHandler` from the
 * app graph (ADR-030). One repository is also everyone else's `TransferCards` (ADR-047). [TransfersBackground] starts with
 * the app: a chat shows the money that arrives without opening the bank.
 */
public val transfersDataModule: Module = module {
    single<TransfersServer> { create(::transfersServer) }
    single<TransfersSync>()
    single<RoomTransfersRepository> { create(::roomTransfersRepository) } binds
        arrayOf(TransfersRepository::class, TransferCards::class)
    single<TransfersBackground>(createdAtStart = true) { create(::transfersBackground) }
}

private fun transfersServer(client: ServerClient, live: LiveConnection): TransfersServer =
    KtorTransfersServer(client, live)

/** The device's time zone is read on every use: it changes when the user travels. */
private fun roomTransfersRepository(
    dao: TransfersDao,
    server: TransfersServer,
    sync: TransfersSync,
    accounts: AccountsSource,
    currentUser: CurrentUser,
): RoomTransfersRepository = RoomTransfersRepository(
    dao,
    server,
    sync,
    accounts,
    currentUser,
    timeZone = { TimeZoneContext.System.currentTimeZone() },
)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun transfersBackground(
    currentUser: CurrentUser,
    sync: TransfersSync,
    dao: TransfersDao,
    handler: CompletedPaymentHandler,
): TransfersBackground = TransfersBackground(currentUser, sync, PaymentDelivery(dao, handler))
    .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
