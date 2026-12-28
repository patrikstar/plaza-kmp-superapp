package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApiErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsRules
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.sql.DriverManager
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeout
import org.testcontainers.postgresql.PostgreSQLContainer

/** Subscriptions on the real server and PostgreSQL (ADR-052). Needs Docker. */
class SubscriptionsServerTest {

    @Test
    fun aSubscriptionIsAddedChangedAndRemoved() = bank { olena, taras ->
        val id = UUID.randomUUID().toString()
        repeat(2) { olena.subscribe(netflix.copy(name = " Netflix "), id).expect(HttpStatusCode.NoContent) }
        assertEquals(
            listOf(
                SubscriptionResponse(
                    id = id,
                    name = "Netflix",
                    amountMinor = 9_99,
                    currency = "EUR",
                    period = SubscriptionPeriods.MONTH,
                    firstOn = "2027-01-31",
                    category = SubscriptionCategories.ENTERTAINMENT,
                    serviceId = "netflix",
                ),
            ),
            olena.subscriptions(),
        )

        olena.subscribe(netflix.copy(amountMinor = 12_99, serviceId = null), id).expect(HttpStatusCode.NoContent)
        val changed = olena.subscriptions().single()
        assertEquals(12_99, changed.amountMinor)
        assertEquals(null, changed.serviceId)

        // Nobody else sees it, takes its id or removes it.
        assertEquals(emptyList(), taras.subscriptions())
        assertProblem(taras.subscribe(netflix, id), HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        assertProblem(taras.unsubscribe(id), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        repeat(2) { olena.unsubscribe(id).expect(HttpStatusCode.NoContent) }
        assertEquals(emptyList(), olena.subscriptions())
    }

    @Test
    fun everythingWrongIsNamed() = bank { olena, _ ->
        val wrong = SubscriptionRequest(
            name = " ",
            amountMinor = 0,
            currency = "GBP",
            period = "decade",
            firstOn = "2027-02-30",
            timeZone = "Europe/Atlantis",
            category = "pets",
        )
        assertEquals(
            mapOf("name" to ValidationCodes.REQUIRED) +
                listOf("amountMinor", "currency", "period", "firstOn", "timeZone", "category")
                    .associateWith { ValidationCodes.INVALID_FORMAT },
            olena.subscribe(wrong).fieldErrors(),
        )
        assertEquals(
            mapOf("name" to ValidationCodes.TOO_LONG, "firstOn" to ValidationCodes.INVALID_FORMAT),
            olena.subscribe(
                netflix.copy(name = "a".repeat(SubscriptionsRules.MAX_NAME_LENGTH + 1), firstOn = "1999-12-31"),
            ).fieldErrors(),
        )
        assertEquals(
            mapOf("serviceId" to ValidationCodes.INVALID_FORMAT),
            olena.subscribe(netflix.copy(serviceId = "no-such-service")).fieldErrors(),
        )
        assertEquals(emptyList(), olena.subscriptions())
    }

    @Test
    fun theCatalogueIsThere() = bank { olena, _ ->
        val services = olena.call(HttpMethod.Get, "$SUBSCRIPTIONS/services").read<ServicesResponse>().services

        assertTrue(services.size > 50, "Only ${services.size}")
        assertEquals("Netflix", services.single { it.id == "netflix" }.name)
        assertEquals(emptyList(), services.filter { it.category !in SubscriptionCategories.ALL })
    }

    @Test
    fun aCardPaysOnTheDayAndOnlyOnce() = bank { olena, _ ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val id = UUID.randomUUID().toString()
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)

        assertEquals(ChargeResponse(today(), ChargeStatuses.PAID), olena.charged(id))
        val line = olena.changes().transactions.last()
        assertEquals(TransactionKinds.CARD_PAYMENT to "Gym", line.kind to line.title)
        assertEquals(card.id to SubscriptionCategories.HEALTH, line.cardId to line.categoryKey)
        assertEquals(before - 100_00, olena.balance())

        // Neither a change nor turning it off and on again pays for the same day twice.
        olena.subscribe(gym(card).copy(amountMinor = 200_00), id).expect(HttpStatusCode.NoContent)
        olena.subscribe(gym(card).copy(cardId = null), id).expect(HttpStatusCode.NoContent)
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)
        delay(SEVERAL_ROUNDS)
        assertEquals(before - 100_00, olena.balance())

        // What was paid stays in the history.
        olena.unsubscribe(id).expect(HttpStatusCode.NoContent)
        assertEquals(line.id, olena.changes().transactions.last().id)
    }

    @Test
    fun earlierDaysAreNotMadeUpFor() = bank { olena, _ ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1).toString()
        olena.subscribe(gym(card).copy(firstOn = yesterday)).expect(HttpStatusCode.NoContent)
        delay(SEVERAL_ROUNDS)

        assertEquals(before, olena.balance())
        assertEquals(null, olena.subscriptions().single().charge)
    }

    /** The day passes while the server is away: one payment, however many days there were. */
    @Test
    fun afterALongStopOnlyTheLatestDayIsPaid() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val today = LocalDate.now(ZoneOffset.UTC)
        val id = UUID.randomUUID().toString()
        val weekly = gym(card).copy(firstOn = today.minusDays(29).toString(), period = SubscriptionPeriods.WEEK)
        olena.subscribe(weekly, id).expect(HttpStatusCode.NoContent)
        postgres.execute("UPDATE subscriptions_subscription SET charge_at = 1")

        assertEquals(ChargeResponse(today.minusDays(1).toString(), ChargeStatuses.PAID), olena.charged(id))
        delay(SEVERAL_ROUNDS)
        assertEquals(before - 100_00, olena.balance())
    }

    @Test
    fun aFailedOneIsTriedAgainAndThenGivenUp() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val id = UUID.randomUUID().toString()
        val expensive = gym(card).copy(amountMinor = before + 1)
        olena.subscribe(expensive, id).expect(HttpStatusCode.NoContent)
        assertEquals(
            ChargeResponse(today(), ChargeStatuses.FAILED, ChargeProblems.NOT_ENOUGH_MONEY),
            olena.charged(id),
        )

        olena.freeze(card, isFrozen = true)
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)
        olena.chargedOnce(id) { it.problem == ChargeProblems.CARD_FROZEN }

        // Three days later.
        postgres.execute("UPDATE subscriptions_charge SET first_tried_at = first_tried_at - 3 * 86400000")
        postgres.execute("UPDATE subscriptions_subscription SET charge_at = 1")
        olena.chargedOnce(id) { it.status == ChargeStatuses.MISSED }
        assertEquals(before, olena.balance())
        assertEquals(card.id, olena.subscriptions().single().cardId, "The next day is tried as usual")
    }

    @Test
    fun aChangeTriesAFailedOneAgainAtOnce() = bank { olena, _ ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val id = UUID.randomUUID().toString()
        olena.freeze(card, isFrozen = true)
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)
        assertEquals(ChargeStatuses.FAILED, olena.charged(id).status)

        olena.freeze(card, isFrozen = false)
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)
        olena.chargedOnce(id) { it.status == ChargeStatuses.PAID }
    }

    /** As when the subscription was saved while the card was being closed. */
    @Test
    fun aCardThatIsGoneIsNoticedOnThePaymentDayToo() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val id = UUID.randomUUID().toString()
        val tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1).toString()
        olena.subscribe(gym(card).copy(firstOn = tomorrow), id).expect(HttpStatusCode.NoContent)
        postgres.execute("UPDATE accounts_card SET closed_at = 1")
        postgres.execute("UPDATE subscriptions_subscription SET charge_at = 1, first_on = '${today()}'")

        assertEquals(ChargeResponse(today(), ChargeStatuses.MISSED, ChargeProblems.CARD_GONE), olena.charged(id))
        assertEquals(null, olena.subscriptions().single().cardId)
    }

    @Test
    fun aClosedCardAsksForAnotherOneBeforeThePaymentDay() = bank { olena, _ ->
        val main = olena.opened("Main", "UAH")
        val card = olena.issuedCard(main)
        val before = olena.balance()
        val tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1).toString()
        val id = UUID.randomUUID().toString()
        olena.subscribe(gym(card).copy(firstOn = tomorrow), id).expect(HttpStatusCode.NoContent)
        val socket = olena.connect()
        socket.nextText() // Listening.

        repeat(2) { olena.close(card).expect(HttpStatusCode.NoContent) }

        val gone = ChargeResponse(tomorrow, ChargeStatuses.MISSED, ChargeProblems.CARD_GONE)
        assertEquals(null to gone, olena.subscriptions().single().let { it.cardId to it.charge })
        assertEquals(
            setOf(AccountsSignal.CHANGED, SubscriptionsSignal.CHANGED),
            setOf(socket.nextText(), socket.nextText()),
        )
        socket.close()

        // Another card pays that very day.
        olena.issueCard(IssueCardRequest(main.id, "visa")).expect(HttpStatusCode.NoContent)
        val other = olena.changes().cards.last()
        olena.subscribe(gym(other).copy(firstOn = tomorrow), id).expect(HttpStatusCode.NoContent)
        assertEquals(other.id to null, olena.subscriptions().single().let { it.cardId to it.charge })
        olena.subscribe(gym(other), id).expect(HttpStatusCode.NoContent)
        assertEquals(ChargeStatuses.PAID, olena.charged(id).status)
        assertEquals(before - 100_00, olena.balance())
    }

    @Test
    fun whatAClosedCardHasPaidStaysPaid() = bank { olena, _ ->
        val main = olena.opened("Main", "UAH")
        val card = olena.issuedCard(main)
        val id = UUID.randomUUID().toString()
        olena.subscribe(gym(card), id).expect(HttpStatusCode.NoContent)
        olena.chargedOnce(id) { it.status == ChargeStatuses.PAID }
        val before = olena.balance()

        olena.close(card).expect(HttpStatusCode.NoContent)
        val nextMonth = olena.subscriptions().single().charge!!
        assertEquals(ChargeProblems.CARD_GONE, nextMonth.problem)
        assertTrue(nextMonth.dueOn > today(), nextMonth.dueOn)
        olena.issueCard(IssueCardRequest(main.id, "visa")).expect(HttpStatusCode.NoContent)
        olena.subscribe(gym(olena.changes().cards.last()), id).expect(HttpStatusCode.NoContent)
        delay(SEVERAL_ROUNDS)

        assertEquals(before, olena.balance())
        assertEquals(card.id, olena.changes().transactions.last().cardId)
    }

    @Test
    fun aClosedAccountTurnsPayingOffAtOnce() = bank { olena, _ ->
        olena.opened("Main", "UAH")
        val euros = olena.opened("Euros", "EUR")
        val id = UUID.randomUUID().toString()
        val tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1).toString()
        val inEuros = gym(olena.issuedCard(euros)).copy(currency = "EUR", firstOn = tomorrow)
        olena.subscribe(inEuros, id).expect(HttpStatusCode.NoContent)

        olena.close(euros).expect(HttpStatusCode.NoContent)

        val subscription = olena.subscriptions().single()
        assertEquals(null to ChargeProblems.CARD_GONE, subscription.cardId to subscription.charge?.problem)
    }

    @Test
    fun onlyMyCardInTheSameCurrencyPays() = bank { olena, taras ->
        val mine = olena.issuedCard(olena.opened("Main", "UAH"))
        val his = taras.issuedCard(taras.opened("Main", "UAH"))
        val wrong = listOf(gym(his), gym(mine).copy(currency = "EUR"), gym(mine).copy(cardId = "${UUID.randomUUID()}"))
        for (request in wrong) {
            val answer = olena.subscribe(request)
            assertProblem(answer, HttpStatusCode.Conflict, SubscriptionsApiErrorCodes.CARD_UNUSABLE)
        }
        assertEquals(emptyList(), olena.subscriptions())
    }

    @Test
    fun theUsersOtherDevicesAreTold() = bank { olena, _ ->
        val socket = olena.connect()
        socket.nextText() // Listening.
        val id = UUID.randomUUID().toString()
        olena.subscribe(netflix, id).expect(HttpStatusCode.NoContent)
        assertEquals(SubscriptionsSignal.CHANGED, socket.nextText())
        olena.unsubscribe(id).expect(HttpStatusCode.NoContent)
        assertEquals(SubscriptionsSignal.CHANGED, socket.nextText())
        socket.close()
    }
}

private const val SUBSCRIPTIONS = "/v1/subscriptions"

private val netflix = SubscriptionRequest(
    name = "Netflix",
    amountMinor = 9_99,
    currency = "EUR",
    period = SubscriptionPeriods.MONTH,
    firstOn = "2027-01-31",
    timeZone = "Europe/Kyiv",
    category = SubscriptionCategories.ENTERTAINMENT,
    serviceId = "netflix",
)

/** Longer than several looks for what is due. */
private val SEVERAL_ROUNDS = 3.seconds

private fun today() = LocalDate.now(ZoneOffset.UTC).toString()

private fun gym(card: CardResponse) = SubscriptionRequest(
    name = "Gym",
    amountMinor = 100_00,
    currency = "UAH",
    period = SubscriptionPeriods.MONTH,
    firstOn = today(),
    timeZone = "UTC",
    category = SubscriptionCategories.HEALTH,
    cardId = card.id,
)

private suspend fun Person.freeze(card: CardResponse, isFrozen: Boolean) =
    call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(isFrozen))
        .expect(HttpStatusCode.NoContent)

private suspend fun Person.charged(id: String): ChargeResponse = chargedOnce(id) { true }

private suspend fun Person.chargedOnce(id: String, isExpected: (ChargeResponse) -> Boolean): ChargeResponse =
    withTimeout(15.seconds) {
        generateSequence { }.asFlow()
            .map { subscriptions().single { it.id == id }.charge }
            .onEach { delay(50.milliseconds) }
            .filterNotNull()
            .first(isExpected)
    }

private fun PostgreSQLContainer.execute(sql: String) {
    DriverManager.getConnection(jdbcUrl, username, password).use { it.createStatement().use { s -> s.execute(sql) } }
}

private suspend fun Person.subscriptions(): List<SubscriptionResponse> =
    call(HttpMethod.Get, SUBSCRIPTIONS).read<SubscriptionsResponse>().subscriptions

private suspend fun Person.subscribe(
    request: SubscriptionRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$SUBSCRIPTIONS/$id", request)

private suspend fun Person.unsubscribe(id: String): HttpResponse = call(HttpMethod.Delete, "$SUBSCRIPTIONS/$id")
