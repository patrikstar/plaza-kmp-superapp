package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.AmountRange
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.DayRange
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferKey
import io.github.patrikstar.plaza.feature.banking.domain.TransferQuote
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

class RoomBankingRepositoryTest {

    private val database = inMemoryDatabase()
    private var nextId = 0
    private val now = Instant.parse("2026-12-20T12:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }

    private fun repository() = RoomBankingRepository(
        dao = database.bankingDao(),
        transactions = database.transactions(),
        clock = clock,
        timeZone = { TimeZone.UTC },
        // Zero-padded, so ids sort like the order they were made in.
        newId = { "id-${(nextId++).toString().padStart(6, '0')}" },
        codes = PaymentCodes(clock) { "123456" },
        processingTime = { 3.seconds },
    )

    private val repository = repository()

    @AfterTest
    fun close() {
        database.close()
    }

    @Test
    fun theDemoBankHasThreeAccountsAndTwoCardsWithPositiveBalances() = runTest {
        val accounts = repository.observeAccounts().first()

        assertEquals(listOf("Everyday", "Travel", "Savings"), accounts.map { it.name })
        assertEquals(listOf(Currency.UAH, Currency.EUR, Currency.UAH), accounts.map { it.currency })
        assertTrue(accounts.all { it.balance.isPositive }, "Balances: ${accounts.map { it.balance }}")
        val cards = repository.observeCards().first()
        assertEquals(accounts.take(2).map { it.id }, cards.map { it.accountId })
    }

    @Test
    fun theDemoBankComesBackAfterTheDatabaseIsEmptied() = runTest {
        val before = repository.observeAccounts().first().map { it.name }

        database.clearAllTables()

        assertEquals(before, repository.observeAccounts().first().map { it.name })
    }

    @Test
    fun theDemoBankIsAddedOnceEvenFromTwoRepositories() = runTest {
        val first = repository.observeAccounts().first()

        val second = repository().observeAccounts().first()

        assertEquals(first, second)
    }

    @Test
    fun aBalanceIsTheSumOfItsLedger() = runTest {
        val everyday = account("Everyday")

        val history = allPages(everyday.id)

        assertEquals(everyday.balance, history.fold(Money.zero(Currency.UAH)) { sum, it -> sum + it.amount })
        assertTrue(history.size > 150, "Only ${history.size} transactions")
    }

    @Test
    fun pagesFollowEachOtherNewestFirstWithoutGapsOrRepeats() = runTest {
        val everyday = account("Everyday")
        val all = repository.transactionsPage(everyday.id, TransactionQuery(), after = null, limit = 10_000)
            .getOrThrow().transactions

        val paged = allPages(everyday.id, pageSize = 7)

        assertEquals(all, paged)
        assertEquals(paged.sortedByDescending { it.occurredAt }.map { it.occurredAt }, paged.map { it.occurredAt })
    }

    @Test
    fun theLastPageHasNoNextCursor() = runTest {
        val savings = account("Savings")
        val count = allPages(savings.id).size

        val page = repository.transactionsPage(savings.id, TransactionQuery(), after = null, limit = count + 1)
            .getOrThrow()

        assertEquals(count, page.transactions.size)
        assertEquals(null, page.next)
    }

    @Test
    fun filtersKeepOneSideOfTheLedger() = runTest {
        val everyday = account("Everyday")

        val moneyIn = allPages(everyday.id, TransactionQuery(TransactionFilter.MoneyIn))
        val moneyOut = allPages(everyday.id, TransactionQuery(TransactionFilter.MoneyOut))

        assertTrue(moneyIn.isNotEmpty() && moneyIn.all { it.amount.isPositive })
        assertTrue(moneyOut.isNotEmpty() && moneyOut.all { it.amount.isNegative })
        assertEquals(allPages(everyday.id).size, moneyIn.size + moneyOut.size)
        assertTrue(moneyOut.all { it.kind == TransactionKind.CardPayment && it.cardLast4 != null })
    }

    @Test
    fun textFindsAnyPartOfTheTitleWithoutCaseOrAccents() = runTest {
        val everyday = account("Everyday")
        val cafe = allPages(everyday.id).filter { it.title == "Bean & Leaf Café" }

        assertTrue(cafe.isNotEmpty())
        assertEquals(cafe, allPages(everyday.id, TransactionQuery(text = "CAFE")))
        assertEquals(cafe, allPages(everyday.id, TransactionQuery(text = " leaf  café ")))
        assertEquals(cafe, allPages(everyday.id, TransactionQuery(text = "ean & l"), pageSize = 3))
    }

    @Test
    fun likeWildcardsArePlainText() = runTest {
        val everyday = account("Everyday")

        assertEquals(emptyList(), allPages(everyday.id, TransactionQuery(text = "%")))
        assertEquals(emptyList(), allPages(everyday.id, TransactionQuery(text = "_")))
    }

    @Test
    fun aPeriodIncludesBothOfItsDays() = runTest {
        val everyday = account("Everyday")
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val period = DayRange(today.minus(9, DateTimeUnit.DAY), today.minus(3, DateTimeUnit.DAY))

        val found = allPages(everyday.id, TransactionQuery(period = period))

        assertEquals(allPages(everyday.id).filter { it.occurredAt.date in period.from..period.to }, found)
        assertEquals(period.to, found.first().occurredAt.date)
        assertEquals(period.from, found.last().occurredAt.date)
    }

    @Test
    fun anAmountRangeIncludesItsEndsAndIgnoresTheSign() = runTest {
        val everyday = account("Everyday")
        val salary = Money(62_000_00, Currency.UAH)
        val streaming = Money(199_00, Currency.UAH)
        fun size(
            transaction: BankTransaction,
        ) = if (transaction.amount.isNegative) -transaction.amount else transaction.amount
        val all = allPages(everyday.id)

        val exact = allPages(everyday.id, TransactionQuery(amount = AmountRange(streaming, streaming)))
        val between = allPages(everyday.id, TransactionQuery(amount = AmountRange(streaming, salary)))
        val atLeast = allPages(everyday.id, TransactionQuery(amount = AmountRange(salary, null)))
        val atMost = allPages(everyday.id, TransactionQuery(amount = AmountRange(null, streaming)))

        assertTrue(exact.isNotEmpty() && exact.all { it.amount == -streaming })
        assertEquals(all.filter { size(it) in streaming..salary }, between)
        assertTrue(between.any { it.amount.isPositive } && between.any { it.amount.isNegative })
        assertEquals(all.filter { size(it) >= salary }, atLeast)
        assertEquals(all.filter { size(it) <= streaming }, atMost)
    }

    @Test
    fun everyConditionHasToHold() = runTest {
        val everyday = account("Everyday")
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val period = DayRange(today.minus(60, DateTimeUnit.DAY), today)

        val query = TransactionQuery(
            filter = TransactionFilter.MoneyOut,
            text = "basket",
            period = period,
            amount = AmountRange(Money(500_00, Currency.UAH), null),
        )
        val found = allPages(everyday.id, query, pageSize = 2)

        val expected = allPages(everyday.id).filter {
            it.title == "Green Basket" && it.occurredAt.date in period.from..period.to &&
                it.amount <= Money(-500_00, Currency.UAH)
        }
        assertTrue(expected.isNotEmpty())
        assertEquals(expected, found)
    }

    @Test
    fun anAmountInAnotherCurrencyIsRefused() = runTest {
        val query = TransactionQuery(amount = AmountRange(Money(1_00, Currency.EUR), null))

        val outcome = repository.transactionsPage(account("Everyday").id, query, after = null, limit = 10)

        assertEquals(BankingErrorCodes.CURRENCY_MISMATCH, (outcome as Outcome.Failure).error.code)
    }

    @Test
    fun aTransferWritesBothSidesAndKeepsItsRate() = runTest {
        val everyday = account("Everyday")
        val travel = account("Travel")
        val rate = ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206")
        val debit = Money(1_000_00, Currency.UAH)

        repository.transfer(request("t1", everyday, travel, TransferQuote(debit, rate.convert(debit), rate)))
            .getOrThrow()

        assertEquals(everyday.balance - debit, account("Everyday").balance)
        assertEquals(travel.balance + Money(20_60, Currency.EUR), account("Travel").balance)
        val latest = repository.transactionsPage(travel.id, TransactionQuery(), null, 1).getOrThrow()
        assertEquals(TransactionKind.TransferIn, latest.transactions.single().kind)
        assertEquals("Everyday", latest.transactions.single().title)
        assertEquals(rate.unscaled, database.bankingDao().transfer("t1")?.rateUnscaled)
    }

    @Test
    fun sendingTheSameTransferTwiceMovesTheMoneyOnce() = runTest {
        val everyday = account("Everyday")
        val savings = account("Savings")
        val amount = Money(500_00, Currency.UAH)
        val request = request("t1", everyday, savings, TransferQuote(amount, amount, rate = null))

        repository.transfer(request).getOrThrow()
        repository.transfer(request).getOrThrow()

        assertEquals(everyday.balance - amount, account("Everyday").balance)
        assertEquals(savings.balance + amount, account("Savings").balance)
    }

    @Test
    fun reusingAKeyForAnotherTransferFails() = runTest {
        val everyday = account("Everyday")
        val savings = account("Savings")
        val small = Money(1_00, Currency.UAH)
        val large = Money(2_00, Currency.UAH)
        repository.transfer(request("t1", everyday, savings, TransferQuote(small, small, null))).getOrThrow()

        val outcome = repository.transfer(request("t1", everyday, savings, TransferQuote(large, large, null)))

        assertEquals(BankingErrorCodes.IDEMPOTENCY_CONFLICT, (outcome as Outcome.Failure).error.code)
    }

    @Test
    fun aTransferCantOverdrawTheAccount() = runTest {
        val savings = account("Savings")
        val everyday = account("Everyday")
        val tooMuch = savings.balance + Money(1, Currency.UAH)

        val outcome = repository.transfer(request("t1", savings, everyday, TransferQuote(tooMuch, tooMuch, null)))

        assertEquals(BankingErrorCodes.INSUFFICIENT_FUNDS, (outcome as Outcome.Failure).error.code)
        assertEquals(savings.balance, account("Savings").balance)
    }

    @Test
    fun concurrentTransfersCantSpendTheSameMoneyTwice() = runTest {
        val savings = account("Savings")
        val everyday = account("Everyday")
        // Each takes more than half: only one of them fits.
        val amount = Money(savings.balance.amountMinor / 2 + 1, Currency.UAH)

        // Real threads, not the test dispatcher: the balance check must hold under actual contention.
        val outcomes = withContext(Dispatchers.Default) {
            (1..WRITERS).map { index ->
                async {
                    repository.transfer(request("t$index", savings, everyday, TransferQuote(amount, amount, null)))
                }
            }.awaitAll()
        }

        assertEquals(1, outcomes.count { it is Outcome.Success })
        assertEquals(savings.balance - amount, account("Savings").balance)
        assertTrue(account("Savings").balance.isPositive)
    }

    @Test
    fun anAccountOfTheWrongCurrencyIsRefused() = runTest {
        val everyday = account("Everyday")
        val travel = account("Travel")
        val amount = Money(10_00, Currency.UAH)

        val outcome = repository.transfer(request("t1", everyday, travel, TransferQuote(amount, amount, null)))

        assertEquals(BankingErrorCodes.CURRENCY_MISMATCH, (outcome as Outcome.Failure).error.code)
    }

    @Test
    fun historyChangesAreSignalledAfterTheFirstState() = runTest {
        val everyday = account("Everyday")
        val savings = account("Savings")
        val amount = Money(10_00, Currency.UAH)

        val signalled = backgroundScope.async(Dispatchers.Default) {
            repository.observeHistoryChanges(everyday.id).first()
        }

        // Room reads the first count on its own thread: a transfer that lands before it is part of that first state,
        // not a change. So keep transferring until one is signalled.
        var sent = 0
        while (!signalled.isCompleted && sent < MAX_TRANSFERS) {
            sent++
            repository.transfer(request("t$sent", everyday, savings, TransferQuote(amount, amount, null))).getOrThrow()
            withContext(Dispatchers.Default) { delay(ROOM_SETTLE) }
        }
        assertTrue(signalled.isCompleted, "No change signalled after $sent transfers")
    }

    @Test
    fun aCardCanBeFrozenAndUnfrozen() = runTest {
        val card = repository.observeCards().first().first()

        repository.setCardFrozen(card.id, isFrozen = true).getOrThrow()
        assertTrue(repository.observeCard(card.id).first()!!.isFrozen)

        repository.setCardFrozen(card.id, isFrozen = false).getOrThrow()
        assertEquals(false, repository.observeCard(card.id).first()!!.isFrozen)
    }

    @Test
    fun freezingAMissingCardIsNotFound() = runTest {
        repository.observeCards().first()

        val outcome = repository.setCardFrozen(CardId("missing"), isFrozen = true)

        assertEquals(CommonErrorCodes.NOT_FOUND, (outcome as Outcome.Failure).error.code)
    }

    @Test
    fun cardPaymentsAreTheSpendingOfTheDaysAskedFor() = runTest {
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val from = today.minus(6, DateTimeUnit.DAY)

        val payments = repository.observeCardPayments(from, today).first()

        assertTrue(payments.isNotEmpty())
        assertTrue(payments.all { it.date in from..today && it.amount.isPositive && it.cardLast4.length == 4 })
        assertTrue(payments.all { it.categoryKey != null })
        assertEquals(payments.sortedByDescending { it.date }, payments)
    }

    private suspend fun account(name: String): BankAccount = repository.observeAccounts().first().first {
        it.name ==
            name
    }

    private suspend fun allPages(
        accountId: AccountId,
        query: TransactionQuery = TransactionQuery(),
        pageSize: Int = 50,
    ): List<BankTransaction> {
        val result = mutableListOf<BankTransaction>()
        var cursor: TransactionCursor? = null
        do {
            val page = repository.transactionsPage(accountId, query, cursor, pageSize).getOrThrow()
            result += page.transactions
            cursor = page.next
        } while (cursor != null)
        return result
    }

    private fun request(key: String, from: BankAccount, to: BankAccount, quote: TransferQuote) =
        TransferRequest(TransferKey(key), from.id, to.id, quote)

    private companion object {
        const val MAX_TRANSFERS = 5
        val ROOM_SETTLE = 200.milliseconds
        const val WRITERS = 8
    }
}
