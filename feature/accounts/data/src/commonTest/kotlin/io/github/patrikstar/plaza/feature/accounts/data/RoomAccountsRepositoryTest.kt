package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AmountRange
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.DayRange
import io.github.patrikstar.plaza.feature.accounts.api.TransactionFilter
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.accounts.api.TransactionStatus
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionStatuses
import io.github.patrikstar.plaza.feature.accounts.database.TransactionEntity
import io.github.patrikstar.plaza.feature.accounts.database.saveTransactions
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

class RoomAccountsRepositoryTest {

    private val bank = AccountsFixture()
    private val server = bank.server
    private val repository = bank.repository

    @AfterTest
    fun close() {
        bank.database.close()
    }

    @Test
    fun aNewCustomerHasNothing() = runTest {
        assertTrue(repository.observeAccounts().first().isEmpty())
        assertTrue(repository.observeCards().first().isEmpty())
    }

    @Test
    fun accountsNeverLoadedAreAnErrorNotAnEmptyBank() = runTest {
        server.failure = offline

        assertFails { repository.observeAccounts().first() }

        server.failure = null
        bank.openAccounts()
        assertEquals(2, repository.observeAccounts().first().size)
    }

    @Test
    fun whatWasLoadedIsReadableOffline() = runTest {
        bank.openAccounts()
        repository.observeAccounts().first()

        server.failure = offline

        assertEquals(listOf("Travel", "Everyday"), repository.observeAccounts().first().map { it.name })
        assertEquals(listOf(eur(1_000_00), uah(50_000_00)), repository.observeAccounts().first().map { it.balance })
        assertEquals(TransactionKind.WelcomeBonus, bank.allPages(AccountsFixture.EVERYDAY).single().kind)
    }

    @Test
    fun anOpenedAccountShowsWithTheCardsIssuedForIt() = runTest {
        repository.openAccount(AccountId("a"), "Savings", Currency.USD).getOrThrow()

        assertEquals(listOf(Currency.USD), repository.observeAccounts().first().map { it.currency })
        assertEquals(emptyList(), repository.observeCards().first())

        repository.issueCard(CardId("1"), AccountId("a"), CardNetwork.Mastercard, "Online").getOrThrow()
        repository.issueCard(CardId("2"), AccountId("a"), CardNetwork.Visa, name = null).getOrThrow()

        val cards = repository.observeCards().first()
        assertEquals(
            listOf(CardNetwork.Mastercard to "Online", CardNetwork.Visa to null),
            cards.map { it.network to it.name },
        )
        assertTrue(cards.all { it.accountId == AccountId("a") })
    }

    @Test
    fun aClosedAccountLeavesWithItsCardsAndKeepsItsHistory() = runTest {
        bank.openAccounts()
        val card = CardId("card-${AccountsFixture.TRAVEL.value}")
        assertNotNull(repository.observeCard(card).first())

        repository.closeAccount(AccountsFixture.TRAVEL).getOrThrow()

        assertEquals(listOf("Everyday"), repository.observeAccounts().first().map { it.name })
        assertEquals(listOf(AccountsFixture.EVERYDAY), repository.observeCards().first().map { it.accountId })
        assertNull(repository.observeCard(card).first())
        val closed = repository.observeClosedAccounts().first().single()
        assertEquals("Travel" to LocalDate(2026, 12, 20), closed.name to closed.closedOn)
        assertEquals(1, bank.allPages(AccountsFixture.TRAVEL).size)
    }

    @Test
    fun theLastClosedAccountComesFirst() = runTest {
        bank.openAccounts()
        repository.closeAccount(AccountsFixture.TRAVEL).getOrThrow()
        repository.closeAccount(AccountsFixture.EVERYDAY).getOrThrow()

        assertEquals(emptyList(), repository.observeAccounts().first())
        assertEquals(listOf("Everyday", "Travel"), repository.observeClosedAccounts().first().map { it.name })
    }

    @Test
    fun savingsAreApartAndEarnEveryDayOfTheBank() = runTest {
        bank.openAccounts()
        server.savings("piggy", "UAH", rateBasisPoints = 1000)
        server.line("piggy", 36_500_00, "Everyday", at = "2026-12-10T09:00:00Z", kind = "transfer_in")

        assertEquals(
            setOf(AccountsFixture.EVERYDAY, AccountsFixture.TRAVEL),
            repository.observeAccounts().first().map {
                it.id
            }.toSet(),
        )
        val savings = repository.observeSavings().first().single()
        assertEquals(AccountKind.Savings, savings.account.kind)
        assertEquals(uah(36_500_00), savings.account.balance)
        assertEquals(1000, savings.rateBasisPoints)
        assertEquals(uah(100_00), savings.earned, "Ten days, today is not over")
        assertEquals(LocalDate(2027, 1, 1), savings.paidOn)

        // Half past midnight in Kyiv.
        bank.now = Instant.parse("2026-12-20T22:30:00Z")
        assertEquals(uah(110_00), repository.observeSavings().first().single().earned)
    }

    @Test
    fun savingsAreOpenedAndClosed() = runTest {
        bank.openAccounts()
        assertEquals(
            mapOf(Currency.UAH to 1000, Currency.EUR to 200),
            repository.savingsRates().getOrThrow(),
        )

        repository.openSavings(AccountId("piggy"), "Piggy bank", Currency.EUR).getOrThrow()
        assertEquals("Piggy bank", repository.observeSavings().first().single().account.name)

        repository.closeAccount(AccountId("piggy")).getOrThrow()
        assertTrue(repository.observeSavings().first().isEmpty())
        assertEquals(AccountKind.Savings, repository.observeClosedAccounts().first().single().kind)
    }

    @Test
    fun aWriteThatCouldNotBeSentChangesNothing() = runTest {
        bank.openAccounts()
        repository.observeAccounts().first()
        server.failure = offline

        val outcome = repository.closeAccount(AccountsFixture.TRAVEL)

        assertEquals(offline, assertIs<Outcome.Failure>(outcome).error)
        assertEquals(2, repository.observeAccounts().first().size)
    }

    @Test
    fun aLineFollowsThePaymentItBelongsTo() = runTest {
        bank.openAccounts()
        val payment = LinePayment("p1", TransactionStatuses.PENDING, purpose = "Вечеря у Львові")
        server.line("everyday", -500_00, "Olena", payment = payment)
        bank.sync.refresh().getOrThrow()
        assertEquals(
            "p1" to TransactionStatus.Pending,
            bank.allPages(AccountsFixture.EVERYDAY).first().let { it.paymentId to it.status },
        )

        server.settle("p1", TransactionStatuses.REJECTED)
        bank.sync.refresh().getOrThrow()

        val found = bank.allPages(AccountsFixture.EVERYDAY, TransactionQuery(text = "львов")).single()
        assertEquals(TransactionStatus.Rejected, found.status)
    }

    @Test
    fun pagesFollowEachOtherNewestFirstWithoutGapsOrRepeats() = runTest {
        history()
        val all = bank.allPages(AccountsFixture.EVERYDAY, pageSize = 1_000)

        val paged = bank.allPages(AccountsFixture.EVERYDAY, pageSize = 3)

        assertEquals(all, paged)
        assertEquals(paged.sortedByDescending { it.occurredAt }, paged)
        assertEquals(HISTORY.size + 1, paged.size)
    }

    @Test
    fun oneLineIsTheSameAsInTheHistory() = runTest {
        history()

        for (line in bank.allPages(AccountsFixture.EVERYDAY)) {
            assertEquals(line, repository.observeTransaction(line.id).first())
        }
        assertNull(repository.observeTransaction(TransactionId("gone")).first())
    }

    @Test
    fun theLastPageHasNoNextCursor() = runTest {
        history()

        val page = repository.transactionsPage(AccountsFixture.EVERYDAY, TransactionQuery(), after = null, limit = 100)
            .getOrThrow()

        assertNull(page.next)
    }

    @Test
    fun filtersKeepOneSideOfTheLedger() = runTest {
        history()

        assertEquals(listOf("Marta", "Plaza"), titles(TransactionQuery(TransactionFilter.MoneyIn)))
        assertEquals(
            listOf("Green Basket", "Bean & Leaf Café", "Green Basket", "Bean & Leaf Café"),
            titles(TransactionQuery(TransactionFilter.MoneyOut)),
        )
    }

    @Test
    fun textFindsAnyPartOfTheTitleWithoutCaseOrAccents() = runTest {
        history()
        val cafe = listOf("Bean & Leaf Café", "Bean & Leaf Café")

        assertEquals(cafe, titles(TransactionQuery(text = "CAFE")))
        assertEquals(cafe, titles(TransactionQuery(text = " leaf  café ")))
        assertEquals(cafe, titles(TransactionQuery(text = "ean & l")))
    }

    @Test
    fun likeWildcardsArePlainText() = runTest {
        history()

        assertTrue(titles(TransactionQuery(text = "%")).isEmpty())
        assertTrue(titles(TransactionQuery(text = "_")).isEmpty())
    }

    @Test
    fun aPeriodIncludesBothOfItsDays() = runTest {
        history()

        val period = DayRange(LocalDate(2026, 12, 10), LocalDate(2026, 12, 12))

        assertEquals(listOf("Bean & Leaf Café", "Marta", "Green Basket"), titles(TransactionQuery(period = period)))
    }

    @Test
    fun anAmountRangeIncludesItsEndsAndIgnoresTheSign() = runTest {
        history()

        assertEquals(
            listOf("Green Basket", "Marta", "Green Basket"),
            titles(TransactionQuery(amount = AmountRange(uah(200_00), uah(700_00)))),
        )
        assertEquals(listOf("Plaza"), titles(TransactionQuery(amount = AmountRange(uah(700_01), null))))
        assertEquals(
            listOf("Bean & Leaf Café", "Bean & Leaf Café"),
            titles(TransactionQuery(amount = AmountRange(null, uah(199_99)))),
        )
    }

    @Test
    fun everyConditionHasToHold() = runTest {
        history()

        val query = TransactionQuery(
            filter = TransactionFilter.MoneyOut,
            text = "basket",
            period = DayRange(LocalDate(2026, 12, 10), LocalDate(2026, 12, 20)),
            amount = AmountRange(uah(500_00), null),
        )

        assertEquals(uah(-700_00), bank.allPages(AccountsFixture.EVERYDAY, query).single().amount)
    }

    @Test
    fun anAmountInAnotherCurrencyIsRefused() = runTest {
        history()
        val query = TransactionQuery(amount = AmountRange(eur(1_00), null))

        val outcome = repository.transactionsPage(AccountsFixture.EVERYDAY, query, after = null, limit = 10)

        assertEquals(AccountsErrorCodes.CURRENCY_MISMATCH, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun historyChangesAreSignalledAfterTheFirstState() = runTest {
        bank.openAccounts()
        repository.observeAccounts().first()

        val signalled = backgroundScope.async(Dispatchers.Default) {
            repository.observeHistoryChanges(AccountsFixture.EVERYDAY).first()
        }

        // Room reads the first state on its own thread: a line that lands before it is part of that state, not a
        // change. So keep adding until one is signalled.
        var added = 0
        while (!signalled.isCompleted && added < MAX_LINES) {
            added++
            server.line("everyday", 1_00, "Marta")
            bank.sync.refresh().getOrThrow()
            withContext(Dispatchers.Default) { delay(ROOM_SETTLE) }
        }
        assertTrue(signalled.isCompleted, "No change signalled after $added lines")
    }

    @Test
    fun aCardCanBeFrozenAndUnfrozen() = runTest {
        bank.openAccounts()
        val card = repository.observeCards().first().first()

        repository.setCardFrozen(card.id, isFrozen = true).getOrThrow()
        assertTrue(repository.observeCard(card.id).first()!!.isFrozen)

        repository.setCardFrozen(card.id, isFrozen = false).getOrThrow()
        assertFalse(repository.observeCard(card.id).first()!!.isFrozen)
    }

    @Test
    fun aClosedCardLeavesAndWhatItPaidKeepsItsNumber() = runTest {
        bank.openAccounts()
        val card = CardId("card-everyday")
        server.line("everyday", -245_00, "Green Basket", cardId = card.value, kind = TransactionKind.CardPayment.key)

        repository.closeCard(card).getOrThrow()

        assertEquals(listOf(AccountsFixture.TRAVEL), repository.observeCards().first().map { it.accountId })
        assertNull(repository.observeCard(card).first())
        assertEquals(2, repository.observeAccounts().first().size)
        val paid = bank.allPages(AccountsFixture.EVERYDAY).single { it.title == "Green Basket" }
        assertEquals("1111", paid.cardLast4)
    }

    @Test
    fun freezingAMissingCardIsNotFound() = runTest {
        val outcome = repository.setCardFrozen(CardId("missing"), isFrozen = true)

        assertEquals(CommonErrorCodes.NOT_FOUND, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun cardPaymentsAreTheSpendingOfTheDaysAskedFor() = runTest {
        bank.openAccounts()
        repository.observeAccounts().first()
        // The server makes none yet (ADR-036), but Budget reads them (ADR-029).
        bank.dao.saveTransactions(
            listOf("2026-12-09T23:59:00Z", "2026-12-10T00:00:00Z", "2026-12-12T23:59:00Z").mapIndexed { index, at ->
                TransactionEntity(
                    id = "c$index",
                    accountId = "everyday",
                    amountMinor = -100L - index,
                    kind = TransactionKind.CardPayment.key,
                    title = "Green Basket",
                    searchText = "green basket",
                    categoryKey = "groceries",
                    cardId = "card-everyday",
                    occurredAt = Instant.parse(at).toEpochMilliseconds(),
                    paymentId = null,
                    status = null,
                )
            },
        )

        val payments = repository.observeCardPayments(LocalDate(2026, 12, 10), LocalDate(2026, 12, 12)).first()

        assertEquals(listOf(uah(1_02), uah(1_01)), payments.map { it.amount })
        assertTrue(payments.all { it.cardLast4 == "1111" && it.categoryKey == "groceries" })
    }

    @Test
    fun aCardsHistoryIsOnlyWhatItPaid() = runTest {
        bank.openAccounts()
        server.line("everyday", -245_00, "Green Basket", "2026-12-10T10:00:00Z", cardId = "card-everyday")
        server.line("everyday", -90_00, "Marta", "2026-12-11T10:00:00Z")
        bank.sync.refresh().getOrThrow()

        assertEquals(listOf("Green Basket"), titles(TransactionQuery(cardId = CardId("card-everyday"))))
        assertEquals(emptyList(), titles(TransactionQuery(cardId = CardId("card-travel"))))
    }

    private suspend fun history() {
        bank.openAccounts()
        HISTORY.forEach { (at, amount, title) -> server.line("everyday", amount, title, at) }
        bank.sync.refresh().getOrThrow()
    }

    private suspend fun titles(query: TransactionQuery) =
        bank.allPages(AccountsFixture.EVERYDAY, query, pageSize = 2).map { it.title }

    private companion object {
        val HISTORY = listOf(
            Triple("2026-12-05T10:00:00Z", -120_00L, "Bean & Leaf Café"),
            Triple("2026-12-10T00:00:00Z", -200_00L, "Green Basket"),
            Triple("2026-12-11T10:00:00Z", 300_00L, "Marta"),
            Triple("2026-12-12T23:59:00Z", -90_00L, "Bean & Leaf Café"),
            Triple("2026-12-13T00:00:00Z", -700_00L, "Green Basket"),
        )
        const val MAX_LINES = 5
        val ROOM_SETTLE = 200.milliseconds
    }
}
