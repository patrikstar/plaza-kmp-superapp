package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest

class TransferBetweenAccountsTest {

    private val everyday = BankAccount(AccountId("a"), "Everyday", "UA1", Money(1_000_00, Currency.UAH))
    private val savings = BankAccount(AccountId("b"), "Savings", "UA2", Money(0, Currency.UAH))
    private val travel = BankAccount(AccountId("c"), "Travel", "UA3", Money(10_00, Currency.EUR))
    private val uahToEur = ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206")
    private val sent = mutableListOf<TransferRequest>()

    private val asked = mutableListOf<Pair<Currency, Currency>>()
    private var rate: Outcome<ExchangeRate> = Outcome.Success(uahToEur)
    private var transferOutcome: Outcome<Unit> = Outcome.Success(Unit)
    private val transfer = TransferBetweenAccounts(FakeRepository())

    @Test
    fun oneCurrencyMovesTheSameAmount() = runTest {
        val quote = transfer.quote(everyday, savings, uah(250_00)).getOrThrow()

        assertEquals(TransferQuote(uah(250_00), uah(250_00), rate = null), quote)
    }

    @Test
    fun anotherCurrencyIsConvertedAtTodaysRate() = runTest {
        val quote = transfer.quote(everyday, travel, uah(1_000_00)).getOrThrow()

        assertEquals(Money(20_60, Currency.EUR), quote.credit)
        assertEquals(uahToEur, quote.rate)
    }

    @Test
    fun refusesWhatCanNeverWork() = runTest {
        assertError(BankingErrorCodes.SAME_ACCOUNT, transfer.quote(everyday, everyday, uah(1_00)))
        assertError(BankingErrorCodes.CURRENCY_MISMATCH, transfer.quote(everyday, savings, Money(1_00, Currency.EUR)))
        assertError(BankingErrorCodes.INSUFFICIENT_FUNDS, transfer.quote(everyday, savings, uah(1_000_01)))
    }

    @Test
    fun anAmountThatConvertsToNothingIsTooSmall() = runTest {
        assertError(BankingErrorCodes.AMOUNT_TOO_SMALL, transfer.quote(everyday, travel, uah(1)))
    }

    @Test
    fun aRatesFailureIsPassedOn() = runTest {
        rate = Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))

        val outcome = transfer.quote(everyday, travel, uah(1_00))

        assertError(CommonErrorCodes.NOT_FOUND, outcome)
    }

    @Test
    fun sendsExactlyTheQuote() = runTest {
        val quote = transfer.quote(everyday, travel, uah(1_000_00)).getOrThrow()

        transfer.send(TransferKey("k"), everyday.id, travel.id, quote).getOrThrow()

        assertEquals(listOf(TransferRequest(TransferKey("k"), everyday.id, travel.id, quote)), sent)
    }

    @Test
    fun theRateIsAskedForOnceUntilTheBankChangesIt() = runTest {
        val quote = transfer.quote(everyday, travel, uah(1_00)).getOrThrow()
        transfer.quote(everyday, travel, uah(10_00)).getOrThrow()
        assertEquals(listOf(Currency.UAH to Currency.EUR), asked)

        rate = Outcome.Success(ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.03"))
        transferOutcome = Outcome.Failure(AppError(BankingErrorCodes.RATE_CHANGED))
        assertError(BankingErrorCodes.RATE_CHANGED, transfer.send(TransferKey("k"), everyday.id, travel.id, quote))

        assertEquals(Money(3, Currency.EUR), transfer.quote(everyday, travel, uah(1_00)).getOrThrow().credit)
    }

    @Test
    fun aQuoteMustAddUp() {
        assertFailsWith<IllegalArgumentException> { TransferQuote(uah(1_00), uah(2_00), rate = null) }
        assertFailsWith<IllegalArgumentException> { TransferQuote(uah(1_000_00), Money(21_00, Currency.EUR), uahToEur) }
    }

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private fun assertError(code: String, outcome: Outcome<*>) {
        assertEquals(code, (outcome as Outcome.Failure).error.code)
    }

    private inner class FakeRepository : BankingRepository {
        override fun observeAccounts(): Flow<List<BankAccount>> = error("Not used")

        override fun observeClosedAccounts(): Flow<List<BankAccount>> = error("Not used")

        override fun observeCards(): Flow<List<BankCard>> = error("Not used")

        override fun observeCard(id: CardId): Flow<BankCard?> = error("Not used")

        override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> =
            error("Not used")

        override suspend fun closeAccount(id: AccountId): Outcome<Unit> = error("Not used")

        override suspend fun issueCard(
            id: CardId,
            accountId: AccountId,
            network: CardNetwork,
            name: String?,
        ): Outcome<Unit> = error("Not used")

        override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> {
            asked += from to to
            return rate
        }

        override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> = error("Not used")

        override suspend fun transactionsPage(
            accountId: AccountId,
            query: TransactionQuery,
            after: TransactionCursor?,
            limit: Int,
        ): Outcome<TransactionPage> = error("Not used")

        override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = error("Not used")

        override suspend fun transfer(request: TransferRequest): Outcome<Unit> {
            sent += request
            return transferOutcome
        }

        override fun observeRecipients(): Flow<List<Recipient>> = error("Not used")

        override fun observePayment(id: PaymentId): Flow<Payment?> = error("Not used")

        override suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode> = error("Not used")

        override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> = error("Not used")
    }
}
