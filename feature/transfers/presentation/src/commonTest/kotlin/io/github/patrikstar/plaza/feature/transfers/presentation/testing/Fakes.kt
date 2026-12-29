package io.github.patrikstar.plaza.feature.transfers.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.Payment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentCode
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.Recipient
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientId
import io.github.patrikstar.plaza.feature.transfers.domain.TransferRequest
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Iban
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal data object Home : Route

internal val EVERYDAY = BankAccount(AccountId("everyday"), "Everyday", "UA903052992990004149123456789", uah(10_000_00))
internal val TRAVEL = BankAccount(AccountId("travel"), "Travel", "UA373220010000026205301234567", eur(500_00))
internal val SAVINGS = BankAccount(AccountId("savings"), "Savings", "UA213223130000026007233566001", uah(0))

internal class FakeAccounts : AccountsSource {
    val accounts = MutableStateFlow(listOf(EVERYDAY, TRAVEL, SAVINGS))
    val savings = MutableStateFlow(emptyList<SavingsAccount>())
    val closedAccounts = MutableStateFlow(emptyList<BankAccount>())

    override fun observeAccounts(): Flow<List<BankAccount>> = accounts

    override fun observeSavings(): Flow<List<SavingsAccount>> = savings

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = closedAccounts

    override fun observeCards(): Flow<List<BankCard>> = flowOf(emptyList())

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = Outcome.Success(TransactionPage(emptyList(), next = null))

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = emptyFlow()

    override suspend fun refresh(): Outcome<Unit> = Outcome.Success(Unit)
}

/** In memory; refuses to transfer more than [accounts] have. */
internal class FakeTransfersRepository(private val accounts: FakeAccounts) : TransfersRepository {
    val transfers = mutableListOf<TransferRequest>()
    var transferOutcome: Outcome<Unit>? = null
    val recipients = MutableStateFlow(listOf(OLENA))
    val payments = MutableStateFlow<List<Payment>>(emptyList())
    val payRequests = mutableListOf<PaymentRequest>()
    val codeRequests = mutableListOf<PaymentRequest>()
    var codeOutcome: Outcome<PaymentCode> = Outcome.Success(PaymentCode(length = CODE.length))
    var rate: Outcome<ExchangeRate> = Outcome.Success(ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206"))

    /** Answers the next sends in order; once empty, every send succeeds with `p<n>`. */
    val sendOutcomes = ArrayDeque<Outcome<PaymentId>>()

    /** Answers in order what the person can receive; once empty, [personCurrencies]. */
    val personOutcomes = ArrayDeque<Outcome<Set<String>>>()
    var personCurrencies = setOf("UAH", "EUR")
    val moneyRequests = mutableListOf<MoneyRequest>()

    /** Answers the next requests for money in order; once empty, every one succeeds. */
    val requestOutcomes = ArrayDeque<Outcome<Unit>>()
    val cards = MutableStateFlow<Map<TransferId, TransferSummary>>(emptyMap())

    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun refresh(): Outcome<Unit> = refreshOutcome

    override fun observeAll(): Flow<Map<TransferId, TransferSummary>> = cards

    override suspend fun decline(id: TransferId): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun cancel(id: TransferId): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> {
        transfers += request
        transferOutcome?.let { return it }
        if (request.quote.debit > accounts.accounts.value.first { it.id == request.from }.balance) {
            return Outcome.Failure(AppError(TransfersErrorCodes.INSUFFICIENT_FUNDS))
        }
        return Outcome.Success(Unit)
    }

    override fun observeRecipients(): Flow<List<Recipient>> = recipients

    override fun observePayment(id: PaymentId): Flow<Payment?> = payments.map { all -> all.firstOrNull { it.id == id } }

    override suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode> {
        codeRequests += request
        return codeOutcome
    }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = rate

    override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> {
        payRequests += request
        return sendOutcomes.removeFirstOrNull() ?: Outcome.Success(PaymentId("p${payRequests.size}"))
    }

    override suspend fun personCurrencies(personId: String): Outcome<Set<String>> =
        personOutcomes.removeFirstOrNull() ?: Outcome.Success(personCurrencies)

    override suspend fun requestMoney(request: MoneyRequest): Outcome<Unit> {
        moneyRequests += request
        return requestOutcomes.removeFirstOrNull() ?: Outcome.Success(Unit)
    }
}

internal const val CODE = "123456"

internal val OLENA = Recipient(
    id = RecipientId("olena"),
    name = "Olena Kovalenko",
    account = RecipientAccount.BankAccount(Iban.parse("UA213223130000026007233566001")!!),
)
