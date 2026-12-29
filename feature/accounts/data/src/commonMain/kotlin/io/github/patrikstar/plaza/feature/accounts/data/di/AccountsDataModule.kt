package io.github.patrikstar.plaza.feature.accounts.data.di

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.accounts.data.AccountsBackground
import io.github.patrikstar.plaza.feature.accounts.data.AccountsServer
import io.github.patrikstar.plaza.feature.accounts.data.AccountsSync
import io.github.patrikstar.plaza.feature.accounts.data.KtorAccountsServer
import io.github.patrikstar.plaza.feature.accounts.data.RoomAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.database.AccountsDao
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import kotlin.time.Clock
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
 * Needs `AccountsDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth. One repository is also everyone else's `AccountsSource` (ADR-047) and
 * Budget's `CardPaymentsSource` (ADR-029). [AccountsBackground] starts with the app: money that arrives shows without
 * opening the bank.
 */
public val accountsDataModule: Module = module {
    single<AccountsServer> { create(::accountsServer) }
    single<AccountsSync>()
    single<RoomAccountsRepository> { create(::roomAccountsRepository) } binds
        arrayOf(AccountsRepository::class, AccountsSource::class, CardPaymentsSource::class)
    single<AccountsBackground>(createdAtStart = true) { create(::accountsBackground) }
}

private fun accountsServer(client: ServerClient, live: LiveConnection): AccountsServer =
    KtorAccountsServer(client, live)

/** The device's time zone is read on every use: it changes when the user travels. */
private fun roomAccountsRepository(
    dao: AccountsDao,
    server: AccountsServer,
    sync: AccountsSync,
): RoomAccountsRepository =
    RoomAccountsRepository(dao, server, sync, Clock.System::now, timeZone = {
        TimeZoneContext.System.currentTimeZone()
    })

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun accountsBackground(currentUser: CurrentUser, sync: AccountsSync): AccountsBackground =
    AccountsBackground(currentUser, sync).apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
