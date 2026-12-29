package io.github.patrikstar.plaza.feature.accounts.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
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
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.navigation.OpenTransfers
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.OpenSplit
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 20)

internal val EVERYDAY = BankAccount(AccountId("everyday"), "Everyday", "UA903052992990004149123456789", uah(10_000_00))
internal val TRAVEL = BankAccount(AccountId("travel"), "Travel", "UA373220010000026205301234567", eur(500_00))
internal val SAVINGS = BankAccount(AccountId("savings"), "Savings", "UA213223130000026007233566001", uah(0))

/** Earn interest, unlike [SAVINGS], which are only called so. */
internal val PIGGY_BANK = SavingsAccount(
    account = BankAccount(AccountId("piggy"), "Piggy bank", "UA21", uah(2_000_00), kind = AccountKind.Savings),
    rateBasisPoints = 1000,
    earned = uah(10_41),
    paidOn = LocalDate(2027, 1, 1),
)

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
internal class FakeAccountsRepository : AccountsRepository {
    val accounts = MutableStateFlow(listOf(EVERYDAY, TRAVEL, SAVINGS))
    val savings = MutableStateFlow(emptyList<SavingsAccount>())
    val closedAccounts = MutableStateFlow(emptyList<BankAccount>())
    var ratesOutcome: Outcome<Map<Currency, Int>> = Outcome.Success(mapOf(Currency.UAH to 1000, Currency.EUR to 250))
    val cards = MutableStateFlow(listOf(VISA))
    val transactions = MutableStateFlow<List<BankTransaction>>(emptyList())
    val historyChanges = MutableSharedFlow<Unit>()

    /** Thrown to whoever starts to follow the history, like a database that can't be read. */
    var historyFailure: Exception? = null
    var pageRequests = 0

    /** What each page was asked with; only the filter, the text and the card narrow the fake's answer. */
    val queries = mutableListOf<TransactionQuery>()
    val opened = mutableListOf<BankAccount>()

    /** Answers the next [closeAccount] calls in order; once empty, every one succeeds. */
    val closeOutcomes = ArrayDeque<Outcome<Unit>>()

    /** Answers the next [closeCard] calls in order; once empty, every one succeeds. */
    val closeCardOutcomes = ArrayDeque<Outcome<Unit>>()

    val issued = mutableListOf<IssuedCard>()

    /** Answers the next [issueCard] calls in order; once empty, every one succeeds. */
    val issueOutcomes = ArrayDeque<Outcome<Unit>>()

    /** Answers the next openings in order; once empty, every one succeeds. */
    val openOutcomes = ArrayDeque<Outcome<Unit>>()

    override fun observeAccounts(): Flow<List<BankAccount>> = accounts

    override fun observeSavings(): Flow<List<SavingsAccount>> = savings

    override suspend fun savingsRates(): Outcome<Map<Currency, Int>> = ratesOutcome

    override suspend fun openSavings(id: AccountId, name: String, currency: Currency): Outcome<Unit> {
        opened += BankAccount(id, name, "UA21", Money(0, currency), kind = AccountKind.Savings)
        return openOutcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
    }

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = closedAccounts

    override fun observeCards(): Flow<List<BankCard>> = cards

    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    override fun observeCard(id: CardId): Flow<BankCard?> = cards.map { cards -> cards.firstOrNull { it.id == id } }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> {
        if (cards.value.none { it.id == id }) return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        cards.update { cards -> cards.map { if (it.id == id) it.copy(isFrozen = isFrozen) else it } }
        return Outcome.Success(Unit)
    }

    override suspend fun closeCard(id: CardId): Outcome<Unit> {
        closeCardOutcomes.removeFirstOrNull()?.let { return it }
        cards.update { cards -> cards.filter { it.id != id } }
        return Outcome.Success(Unit)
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

    override fun observeTransaction(id: TransactionId): Flow<BankTransaction?> =
        transactions.map { all -> all.firstOrNull { it.id == id } }

    override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> {
        opened += BankAccount(id, name, "UA21", Money(0, currency))
        return openOutcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
    }

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> {
        closeOutcomes.removeFirstOrNull()?.let { return it }
        val account = (accounts.value + savings.value.map { it.account }).first { it.id == id }
        closedAccounts.update { listOf(account.copy(closedOn = TODAY)) + it }
        accounts.update { it - account }
        savings.update { all -> all.filter { it.account.id != id } }
        cards.update { cards -> cards.filter { it.accountId != id } }
        return Outcome.Success(Unit)
    }

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> {
        issued += IssuedCard(id, accountId, network, name)
        return issueOutcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
    }
}

internal data class IssuedCard(val id: CardId, val accountId: AccountId, val network: CardNetwork, val name: String?)

/** Remembers what was opened: Transfers and the bank's main screen are other features. */
internal class FakeOpenTransfers : OpenTransfers {
    val transfersFrom = mutableListOf<String>()
    val payments = mutableListOf<String>()

    override fun transfer(fromAccountId: String) {
        transfersFrom += fromAccountId
    }

    override fun payment(paymentId: String) {
        payments += paymentId
    }
}

/** Remembers what Split was asked to open. */
internal class FakeOpenSplit : OpenSplit {
    val shared = mutableListOf<BankPayment>()
    val groups = mutableListOf<String>()

    override fun share(payment: BankPayment) {
        shared += payment
    }

    override fun group(groupId: String) {
        groups += groupId
    }
}
