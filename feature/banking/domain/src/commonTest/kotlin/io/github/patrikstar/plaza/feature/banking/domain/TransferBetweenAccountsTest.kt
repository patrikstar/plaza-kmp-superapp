package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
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

    private fun useCase(rate: Outcome<ExchangeRate> = Outcome.Success(uahToEur)) = TransferBetweenAccounts(
        repository = RecordingRepository(sent),
        rates = ExchangeRateSource { _, _ -> rate },
    )

    @Test
    fun oneCurrencyMovesTheSameAmount() = runTest {
        val quote = useCase().quote(everyday, savings, uah(250_00)).getOrThrow()

        assertEquals(TransferQuote(uah(250_00), uah(250_00), rate = null), quote)
    }

    @Test
    fun anotherCurrencyIsConvertedAtTodaysRate() = runTest {
        val quote = useCase().quote(everyday, travel, uah(1_000_00)).getOrThrow()

        assertEquals(Money(20_60, Currency.EUR), quote.credit)
        assertEquals(uahToEur, quote.rate)
    }

    @Test
    fun refusesWhatCanNeverWork() = runTest {
        assertError(BankingErrorCodes.SAME_ACCOUNT, useCase().quote(everyday, everyday, uah(1_00)))
        assertError(BankingErrorCodes.CURRENCY_MISMATCH, useCase().quote(everyday, savings, Money(1_00, Currency.EUR)))
        assertError(BankingErrorCodes.INSUFFICIENT_FUNDS, useCase().quote(everyday, savings, uah(1_000_01)))
    }

    @Test
    fun anAmountThatConvertsToNothingIsTooSmall() = runTest {
        assertError(BankingErrorCodes.AMOUNT_TOO_SMALL, useCase().quote(everyday, travel, uah(1)))
    }

    @Test
    fun aRatesFailureIsPassedOn() = runTest {
        val outcome = useCase(Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))).quote(everyday, travel, uah(1_00))

        assertError(CommonErrorCodes.NOT_FOUND, outcome)
    }

    @Test
    fun sendsExactlyTheQuote() = runTest {
        val useCase = useCase()
        val quote = useCase.quote(everyday, travel, uah(1_000_00)).getOrThrow()

        useCase.send(TransferKey("k"), everyday.id, travel.id, quote).getOrThrow()

        assertEquals(listOf(TransferRequest(TransferKey("k"), everyday.id, travel.id, quote)), sent)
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

    private class RecordingRepository(private val sent: MutableList<TransferRequest>) : BankingRepository {
        override fun observeAccounts(): Flow<List<BankAccount>> = error("Not used")

        override fun observeCards(): Flow<List<BankCard>> = error("Not used")

        override fun observeCard(id: CardId): Flow<BankCard?> = error("Not used")

        override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> = error("Not used")

        override suspend fun transactionsPage(
            accountId: AccountId,
            filter: TransactionFilter,
            after: TransactionCursor?,
            limit: Int,
        ): Outcome<TransactionPage> = error("Not used")

        override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = error("Not used")

        override suspend fun transfer(request: TransferRequest): Outcome<Unit> {
            sent += request
            return Outcome.Success(Unit)
        }

        override fun observeRecipients(): Flow<List<Recipient>> = error("Not used")

        override fun observePayment(id: PaymentId): Flow<Payment?> = error("Not used")

        override suspend fun requestPaymentCode(key: TransferKey): Outcome<PaymentCode> = error("Not used")

        override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> = error("Not used")
    }
}
