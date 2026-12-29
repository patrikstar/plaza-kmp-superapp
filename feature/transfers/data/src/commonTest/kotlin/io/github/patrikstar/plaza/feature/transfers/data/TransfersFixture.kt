package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPayment
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.TimeZone

/** The whole data layer on one in-memory database, with a hand-driven server. */
internal class TransfersFixture {
    val database = inMemoryDatabase()
    val dao = database.transfersDao()
    val server = FakeTransfersServer()
    val accounts = FakeAccounts()
    val user = MutableStateFlow<String?>(FakeTransfersServer.ME)
    private val currentUser = object : CurrentUser {
        override val id = user
    }
    val sync = TransfersSync(dao, database.transactions(), server, currentUser)
    val repository = RoomTransfersRepository(dao, server, sync, accounts, currentUser) { TimeZone.UTC }

    val told = mutableListOf<CompletedPayment>()
    var handlerAccepts = true
    val delivery = PaymentDelivery(dao) { payment ->
        told += payment
        handlerAccepts
    }

    companion object {
        val EVERYDAY = AccountId("everyday")
        val TRAVEL = AccountId("travel")
    }
}

/** Transfers only ask the accounts to catch up. */
internal class FakeAccounts : AccountsSource {
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return Outcome.Success(Unit)
    }

    override fun observeAccounts(): Flow<List<BankAccount>> = emptyFlow()

    override fun observeSavings(): Flow<List<SavingsAccount>> = emptyFlow()

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = emptyFlow()

    override fun observeCards(): Flow<List<BankCard>> = emptyFlow()

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = Outcome.Success(TransactionPage(emptyList(), next = null))

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = emptyFlow()
}

internal val offline = AppError(ClientErrorCodes.NO_CONNECTION)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)
