package io.github.patrikstar.plaza.feature.banking.presentation.testing

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.CardExpiry
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionFilter
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 20)

internal val EVERYDAY = BankAccount(AccountId("everyday"), "Everyday", "UA903052992990004149123456789", uah(10_000_00))
internal val TRAVEL = BankAccount(AccountId("travel"), "Travel", "UA373220010000026205301234567", eur(500_00))
internal val SAVINGS = BankAccount(AccountId("savings"), "Savings", "UA213223130000026007233566001", uah(0))

internal val VISA = BankCard(
    id = CardId("visa"),
    accountId = EVERYDAY.id,
    network = CardNetwork.Visa,
    number = CardNumber("4111111111111111"),
    expiry = CardExpiry(8, 2029),
    cvv = "417",
    holder = "PLAZA CUSTOMER",
    isFrozen = false,
)

internal fun transaction(
    id: String,
    amount: Money,
    at: LocalDateTime,
    kind: TransactionKind = if (amount.isPositive) TransactionKind.Income else TransactionKind.CardPayment,
    accountId: AccountId = EVERYDAY.id,
) = BankTransaction(
    id = TransactionId(id),
    accountId = accountId,
    amount = amount,
    kind = kind,
    title = "Title $id",
    categoryKey = null,
    cardLast4 = if (kind == TransactionKind.CardPayment) "1111" else null,
    occurredAt = at,
)

/** In memory; history pages are cut from [transactions] (newest first) like the real keyset pages. */
internal class FakeAccounts : AccountsSource {
    val accounts = MutableStateFlow(listOf(EVERYDAY, TRAVEL, SAVINGS))
    val savings = MutableStateFlow(emptyList<SavingsAccount>())
    val closedAccounts = MutableStateFlow(emptyList<BankAccount>())
    val cards = MutableStateFlow(listOf(VISA))
    val transactions = MutableStateFlow<List<BankTransaction>>(emptyList())
    val historyChanges = MutableSharedFlow<Unit>()

    /** Thrown to whoever starts to follow the history, like a database that can't be read. */
    var historyFailure: Exception? = null
    var pageRequests = 0

    /** What each page was asked with; only the filter, the text and the card narrow the fake's answer. */
    val queries = mutableListOf<TransactionQuery>()

    override fun observeAccounts(): Flow<List<BankAccount>> = accounts

    override fun observeSavings(): Flow<List<SavingsAccount>> = savings

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = closedAccounts

    override fun observeCards(): Flow<List<BankCard>> = cards

    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> {
        pageRequests++
        queries += query
        val matching = transactions.value.filter { transaction ->
            transaction.accountId == accountId &&
                (query.cardId == null || transaction.cardLast4 == lastDigits(query.cardId)) &&
                when (query.filter) {
                    TransactionFilter.All -> true
                    TransactionFilter.MoneyIn -> transaction.amount.isPositive
                    TransactionFilter.MoneyOut -> transaction.amount.isNegative
                } &&
                transaction.title.contains(query.text)
        }
        val start = after?.let { cursor -> matching.indexOfFirst { it.id.value == cursor.id } + 1 } ?: 0
        val page = matching.drop(start).take(limit)
        val next = page.takeIf { it.size == limit }?.last()?.let { TransactionCursor(0, it.id.value) }
        return Outcome.Success(TransactionPage(page, next))
    }

    private fun lastDigits(id: CardId?): String? = cards.value.firstOrNull { it.id == id }?.number?.last4

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> =
        historyChanges.onStart { historyFailure?.let { throw it } }
}
