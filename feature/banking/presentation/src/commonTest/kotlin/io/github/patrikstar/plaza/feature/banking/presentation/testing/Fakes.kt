package io.github.patrikstar.plaza.feature.banking.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardExpiry
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.Payment
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.Recipient
import io.github.patrikstar.plaza.feature.banking.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.banking.domain.RecipientId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionPage
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Iban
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

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

internal fun eur(minor: Long) = Money(minor, Currency.EUR)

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
internal class FakeBankingRepository : BankingRepository {
    val accounts = MutableStateFlow(listOf(EVERYDAY, TRAVEL, SAVINGS))
    val closedAccounts = MutableStateFlow(emptyList<BankAccount>())
    val cards = MutableStateFlow(listOf(VISA))
    val transactions = MutableStateFlow<List<BankTransaction>>(emptyList())
    val historyChanges = MutableSharedFlow<Unit>()

    /** Thrown to whoever starts to follow the history, like a database that can't be read. */
    var historyFailure: Exception? = null
    val transfers = mutableListOf<TransferRequest>()
    var transferOutcome: Outcome<Unit>? = null
    var pageRequests = 0

    /** What each page was asked with; only the filter, the text and the card narrow the fake's answer. */
    val queries = mutableListOf<TransactionQuery>()
    val recipients = MutableStateFlow(listOf(OLENA))
    val payments = MutableStateFlow<List<Payment>>(emptyList())
    val payRequests = mutableListOf<PaymentRequest>()
    val codeRequests = mutableListOf<PaymentRequest>()
    var codeOutcome: Outcome<PaymentCode> = Outcome.Success(PaymentCode(length = CODE.length))
    val opened = mutableListOf<BankAccount>()

    /** Answers the next [closeAccount] calls in order; once empty, every one succeeds. */
    val closeOutcomes = ArrayDeque<Outcome<Unit>>()

    val issued = mutableListOf<IssuedCard>()

    /** Answers the next [issueCard] calls in order; once empty, every one succeeds. */
    val issueOutcomes = ArrayDeque<Outcome<Unit>>()

    /** Answers the next openings in order; once empty, every one succeeds. */
    val openOutcomes = ArrayDeque<Outcome<Unit>>()
    var rate: Outcome<ExchangeRate> = Outcome.Success(ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206"))

    /** Answers the next sends in order; once empty, every send succeeds with `p<n>`. */
    val sendOutcomes = ArrayDeque<Outcome<PaymentId>>()

    override fun observeAccounts(): Flow<List<BankAccount>> = accounts

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = closedAccounts

    override fun observeCards(): Flow<List<BankCard>> = cards

    override fun observeCard(id: CardId): Flow<BankCard?> = cards.map { cards -> cards.firstOrNull { it.id == id } }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> {
        if (cards.value.none { it.id == id }) return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        cards.update { cards -> cards.map { if (it.id == id) it.copy(isFrozen = isFrozen) else it } }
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

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> {
        transfers += request
        transferOutcome?.let { return it }
        if (request.quote.debit > accounts.value.first { it.id == request.from }.balance) {
            return Outcome.Failure(AppError(BankingErrorCodes.INSUFFICIENT_FUNDS))
        }
        return Outcome.Success(Unit)
    }

    override fun observeRecipients(): Flow<List<Recipient>> = recipients

    override fun observePayment(id: PaymentId): Flow<Payment?> = payments.map { all -> all.firstOrNull { it.id == id } }

    override suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode> {
        codeRequests += request
        return codeOutcome
    }

    override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> {
        opened += BankAccount(id, name, "UA21", Money(0, currency))
        return openOutcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
    }

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> {
        closeOutcomes.removeFirstOrNull()?.let { return it }
        val account = accounts.value.first { it.id == id }
        closedAccounts.update { listOf(account.copy(closedOn = TODAY)) + it }
        accounts.update { it - account }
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

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = rate

    override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> {
        payRequests += request
        return sendOutcomes.removeFirstOrNull() ?: Outcome.Success(PaymentId("p${payRequests.size}"))
    }
}

internal data class IssuedCard(val id: CardId, val accountId: AccountId, val network: CardNetwork, val name: String?)

internal const val CODE = "123456"

internal val OLENA = Recipient(
    id = RecipientId("olena"),
    name = "Olena Kovalenko",
    account = RecipientAccount.BankAccount(Iban.parse("UA213223130000026007233566001")!!),
)
