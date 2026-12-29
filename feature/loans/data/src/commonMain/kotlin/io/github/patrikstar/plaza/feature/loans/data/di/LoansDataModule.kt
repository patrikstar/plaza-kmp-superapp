package io.github.patrikstar.plaza.feature.loans.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.loans.api.LoansSource
import io.github.patrikstar.plaza.feature.loans.data.ContractLoanCost
import io.github.patrikstar.plaza.feature.loans.data.KtorLoansServer
import io.github.patrikstar.plaza.feature.loans.data.LoansBackground
import io.github.patrikstar.plaza.feature.loans.data.LoansServer
import io.github.patrikstar.plaza.feature.loans.data.ServerLoansRepository
import io.github.patrikstar.plaza.feature.loans.database.LoansDao
import io.github.patrikstar.plaza.feature.loans.domain.CalculateLoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `LoansDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`, `LiveConnection`
 * and `CurrentUser` from Auth. [LoansBackground] starts with the app: the main screen shows the loans.
 */
public val loansDataModule: Module = module {
    single<LoansServer> { create(::loansServer) }
    single<ServerLoansRepository> { create(::loansRepository) } binds
        arrayOf(LoansRepository::class, LoansSource::class)
    single<LoansBackground>(createdAtStart = true) { create(::loansBackground) }
    // An object: nothing to construct, so the classic `single { }`.
    single<CalculateLoanCost> { ContractLoanCost }
}

private fun loansServer(client: ServerClient, live: LiveConnection): LoansServer = KtorLoansServer(client, live)

private fun loansRepository(
    server: LoansServer,
    dao: LoansDao,
    transactions: DatabaseTransactions,
    currentUser: CurrentUser,
): ServerLoansRepository = ServerLoansRepository(server, dao, transactions, currentUser)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun loansBackground(currentUser: CurrentUser, repository: ServerLoansRepository): LoansBackground =
    LoansBackground(currentUser, repository).apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
