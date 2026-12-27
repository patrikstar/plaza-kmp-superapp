package io.github.patrikstar.plaza.feature.subscriptions.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServiceResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApiErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsRules
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeProblem
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionCategory
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionRules
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class ServerSubscriptionsRepositoryTest {
    private val database = inMemoryDatabase()
    private val userId = MutableStateFlow<String?>("me")
    private val server = FakeSubscriptionsServer()
    private var today = LocalDate(2026, 12, 26)
    private val repository = ServerSubscriptionsRepository(
        server = server,
        dao = database.subscriptionsDao(),
        transactions = database.transactions(),
        currentUser = object : CurrentUser {
            override val id = userId
        },
        today = { today },
        timeZone = { TimeZone.UTC },
    )

    @AfterTest
    fun close() = database.close()

    @Test
    fun theNextPaymentIsFirst() = runTest {
        server.subscriptions = listOf(
            subscription("gym", firstOn = "2026-12-20"),
            subscription("cloud", firstOn = "2027-03-01"),
            subscription("Music", firstOn = "2026-10-31"),
            subscription("film", firstOn = "2026-11-30", period = SubscriptionPeriods.WEEK),
        )

        assertEquals(
            listOf(
                "film" to LocalDate(2026, 12, 28),
                "Music" to LocalDate(2026, 12, 31),
                "gym" to LocalDate(2027, 1, 20),
                "cloud" to LocalDate(2027, 3, 1),
            ),
            repository.observeSubscriptions().first().map { it.name to it.nextOn },
        )
    }

    @Test
    fun whatIsKnownOpensWithoutAConnection() = runTest {
        server.failure = ClientErrorCodes.NO_CONNECTION
        assertFailsWith<Exception>("Not loaded isn't none") { repository.observeSubscriptions().first() }
        assertEquals(emptyList(), repository.observeKnown().first())
        assertFailsWith<Exception> { repository.observeServices().first() }

        server.failure = null
        server.subscriptions = listOf(subscription("gym"))
        repository.observeSubscriptions().first()
        repository.observeServices().first()
        server.failure = ClientErrorCodes.NO_CONNECTION

        assertEquals("gym", repository.observeSubscriptions().first().single().name)
        assertEquals(listOf("Netflix"), repository.observeServices().first().map { it.name })
    }

    @Test
    fun aChangeGoesToTheServerAndShows() = runTest {
        val draft = SubscriptionDraft(
            name = "Netflix",
            price = Money(9_99, Currency.EUR),
            period = BillingPeriod.Quarter,
            firstOn = LocalDate(2027, 1, 31),
            category = SubscriptionCategory.Entertainment,
            serviceId = "netflix",
            cardId = "card",
        )
        repository.observeServices().first()
        repository.save(SubscriptionId("a"), draft).getOrThrow()

        val request = checkNotNull(server.lastRequest)
        assertEquals(
            listOf("9.99", "quarter", "2027-01-31", "entertainment", TimeZone.UTC.id),
            listOf(
                "${request.amountMinor / 100}.${request.amountMinor % 100}",
                request.period,
                request.firstOn,
                request.category,
                request.timeZone,
            ),
        )
        assertEquals("card", request.cardId)
        val saved = repository.observeKnown().first().single()
        assertEquals(
            SubscriptionService("netflix", "Netflix", SubscriptionCategory.Entertainment, 0xE50914),
            saved.service,
        )
        assertEquals(draft.price, saved.price)

        repository.remove(SubscriptionId("a")).getOrThrow()
        assertEquals(emptyList(), repository.observeKnown().first())

        server.failure = ClientErrorCodes.NO_CONNECTION
        assertIs<Outcome.Failure>(repository.save(SubscriptionId("b"), draft))
        assertEquals(emptyList(), repository.observeKnown().first())
    }

    @Test
    fun theServersSignalRefreshes() = runTest {
        server.subscriptions = listOf(subscription("gym"))
        backgroundScope.launch { repository.run() }

        repository.observeKnown().test {
            var shown = awaitItem()
            while (shown.isEmpty()) shown = awaitItem()
            assertEquals("gym", shown.single().name)
            server.signals.subscriptionCount.first { it > 0 }
            server.subscriptions = emptyList()
            server.signals.emit(Unit)
            assertEquals(emptyList(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The app stays in memory over night: the same answer has other dates now. */
    @Test
    fun theDatesMoveWithTheDay() = runTest {
        server.subscriptions = listOf(subscription("gym", firstOn = "2026-12-26"))
        repository.observeSubscriptions().first()

        repository.observeKnown().test {
            assertEquals(LocalDate(2026, 12, 26), awaitItem().single().nextOn)
            today = LocalDate(2026, 12, 27)
            repository.observeSubscriptions().first()
            repository.remove(SubscriptionId("none")).getOrThrow()
            assertEquals(LocalDate(2027, 1, 26), awaitItem().single().nextOn)
        }
    }

    @Test
    fun whatTheCardHasPaidIsNotNextAnyMore() = runTest {
        val paid = subscription("gym", firstOn = "2026-12-26")
            .copy(cardId = "card", charge = ChargeResponse("2026-12-26", ChargeStatuses.PAID))
        server.subscriptions = listOf(paid)

        val shown = repository.observeSubscriptions().first().single()
        assertEquals(LocalDate(2027, 1, 26), shown.nextOn)
        assertEquals("card", shown.cardId)
        assertNull(shown.problemOn(today))
    }

    @Test
    fun aProblemShowsWhileSomethingCanBeDone() = runTest {
        suspend fun problem(status: String, problem: String, cardId: String? = "card"): ChargeProblem? {
            val charge = ChargeResponse("2026-12-26", status, problem)
            server.subscriptions = listOf(subscription("gym").copy(cardId = cardId, charge = charge))
            repository.remove(SubscriptionId("none")).getOrThrow()
            return repository.observeKnown().first().single().problemOn(today)?.problem
        }
        assertEquals(ChargeProblem.CardFrozen, problem(ChargeStatuses.FAILED, ChargeProblems.CARD_FROZEN))
        assertEquals(ChargeProblem.CardGone, problem(ChargeStatuses.MISSED, ChargeProblems.CARD_GONE, cardId = null))
        assertEquals(ChargeProblem.NotEnoughMoney, problem(ChargeStatuses.MISSED, ChargeProblems.NOT_ENOUGH_MONEY))
        today = LocalDate(2027, 1, 15)
        assertNull(problem(ChargeStatuses.MISSED, ChargeProblems.NOT_ENOUGH_MONEY))
    }

    @Test
    fun whatANewerServerSendsDoesNotBreakTheList() = runTest {
        server.subscriptions = listOf(
            subscription("gym").copy(category = "pets", serviceId = "brand-new"),
            subscription("cloud", period = "decade"),
        )

        val shown = repository.observeSubscriptions().first().single()
        assertEquals("gym" to SubscriptionCategory.Other, shown.name to shown.category)
        assertNull(shown.service)
    }

    @Test
    fun nothingIsSavedAfterASignOut() = runTest {
        server.subscriptions = listOf(subscription("gym"))
        server.onRequest = { userId.value = null }
        repository.remove(SubscriptionId("other"))

        assertEquals(emptyList(), repository.observeKnown().first())
    }

    @Test
    fun theRulesAreTheServers() {
        assertEquals(SubscriptionsRules.MAX_NAME_LENGTH, SubscriptionRules.MAX_NAME_LENGTH)
        assertEquals(SubscriptionsRules.MAX_AMOUNT_MINOR, SubscriptionRules.MAX_AMOUNT_MINOR)
        assertEquals(SubscriptionsRules.FIRST_YEARS, SubscriptionRules.firstYears)
        assertEquals(SubscriptionsRules.CURRENCIES, SubscriptionRules.currencies.map { it.code })
        assertEquals(SubscriptionsApiErrorCodes.CARD_UNUSABLE, SubscriptionsErrorCodes.CARD_UNUSABLE)
        assertEquals(SubscriptionPeriods.ALL.size, BillingPeriod.entries.size)
        assertEquals(SubscriptionCategories.ALL.size, SubscriptionCategory.entries.size)
    }
}

private fun subscription(
    name: String,
    firstOn: String = "2026-12-20",
    period: String = SubscriptionPeriods.MONTH,
) = SubscriptionResponse(
    id = name,
    name = name,
    amountMinor = 100_00,
    currency = "UAH",
    period = period,
    firstOn = firstOn,
    category = SubscriptionCategories.OTHER,
)

/** With a [failure] every request fails. */
private class FakeSubscriptionsServer : SubscriptionsServer {
    var subscriptions = emptyList<SubscriptionResponse>()
    var failure: String? = null
    var onRequest: () -> Unit = {}
    var lastRequest: SubscriptionRequest? = null
    val signals = MutableSharedFlow<Unit>()

    private fun <T> answer(value: () -> T): Outcome<T> {
        onRequest()
        return failure?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(value())
    }

    override suspend fun subscriptions() = answer { SubscriptionsResponse(subscriptions) }

    override suspend fun services() = answer {
        ServicesResponse(
            listOf(ServiceResponse("netflix", "Netflix", SubscriptionCategories.ENTERTAINMENT, "#E50914")),
        )
    }

    override suspend fun save(id: String, subscription: SubscriptionRequest) = answer {
        lastRequest = subscription
        val saved = SubscriptionResponse(
            id = id,
            name = subscription.name,
            amountMinor = subscription.amountMinor,
            currency = subscription.currency,
            period = subscription.period,
            firstOn = subscription.firstOn,
            category = subscription.category,
            serviceId = subscription.serviceId,
        )
        subscriptions = subscriptions.filterNot { it.id == id } + saved
    }

    override suspend fun delete(id: String) = answer { subscriptions = subscriptions.filterNot { it.id == id } }

    override suspend fun listen(onChange: suspend () -> Unit) = signals.collect { onChange() }
}
