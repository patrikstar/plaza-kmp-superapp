package io.github.patrikstar.plaza.app.database.di

import io.github.patrikstar.plaza.app.database.PlazaDatabase
import io.github.patrikstar.plaza.app.database.plazaDatabase
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.accounts.database.AccountsDao
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.loans.database.LoansDao
import io.github.patrikstar.plaza.feature.marketplace.database.MarketplaceDao
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionsDao
import io.github.patrikstar.plaza.feature.tickets.database.TicketsDao
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs a `DatabaseDirectory` from the assembler. One database for the life of the app: Room keeps its connections
 * open. Each feature's data module asks for its DAO and [DatabaseTransactions].
 */
public val plazaDatabaseModule: Module = module {
    single<PlazaDatabase> { create(::openPlazaDatabase) }
    single<DatabaseTransactions> { create(::databaseTransactions) }
    single<AccountsDao> { create(::accountsDao) }
    single<BudgetDao> { create(::budgetDao) }
    single<ChatDao> { create(::chatDao) }
    single<LoansDao> { create(::loansDao) }
    single<MarketplaceDao> { create(::marketplaceDao) }
    single<SplitDao> { create(::splitDao) }
    single<SubscriptionsDao> { create(::subscriptionsDao) }
    single<TicketsDao> { create(::ticketsDao) }
    single<TransfersDao> { create(::transfersDao) }
}

private fun openPlazaDatabase(directory: DatabaseDirectory): PlazaDatabase = directory.plazaDatabase()

private fun databaseTransactions(database: PlazaDatabase): DatabaseTransactions = database.transactions()

private fun accountsDao(database: PlazaDatabase): AccountsDao = database.accountsDao()

private fun budgetDao(database: PlazaDatabase): BudgetDao = database.budgetDao()

private fun chatDao(database: PlazaDatabase): ChatDao = database.chatDao()

private fun loansDao(database: PlazaDatabase): LoansDao = database.loansDao()

private fun marketplaceDao(database: PlazaDatabase): MarketplaceDao = database.marketplaceDao()

private fun splitDao(database: PlazaDatabase): SplitDao = database.splitDao()

private fun subscriptionsDao(database: PlazaDatabase): SubscriptionsDao = database.subscriptionsDao()

private fun ticketsDao(database: PlazaDatabase): TicketsDao = database.ticketsDao()

private fun transfersDao(database: PlazaDatabase): TransfersDao = database.transfersDao()
