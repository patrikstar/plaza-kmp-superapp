package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

/** Tickets on the real server and PostgreSQL (ADR-056). Needs Docker. */
class TicketsServerTest {

    @Test
    fun trainsAreFoundWithTheirFreeSeats() = bank { olena, taras ->
        val cities = olena.call(HttpMethod.Get, "$TICKETS/cities").read<CitiesResponse>().cities
        assertEquals(cities.map { it.name }.sorted(), cities.map { it.name })
        assertEquals("Київ", cities.single { it.id == "KYI" }.localNames["uk"])

        // Two people ask at once: nobody gets a train twice.
        val (first, second) = coroutineScope {
            listOf(olena, taras).map { async { it.trains() } }.awaitAll()
        }
        assertEquals(first, second)
        assertEquals(4, first.size)
        assertEquals(first.map { it.event.startsAt }.sorted(), first.map { it.event.startsAt })
        first.forEach { offer ->
            val train = assertNotNull(offer.event.train)
            assertEquals("KYI" to "LVI", train.from to train.to)
            assertEquals(tomorrow(), Instant.ofEpochMilli(offer.event.startsAt).atZone(kyiv).toLocalDate())
            assertTrue(train.arrivesAt > offer.event.startsAt)
            assertEquals(offer.classes.map { it.priceMinor }.sorted(), offer.classes.map { it.priceMinor })

            val seats = olena.plan(offer).seatIds()
            val taken = olena.taken(offer)
            assertTrue(seats.containsAll(taken))
            assertEquals(seats.size - taken.size, offer.classes.sumOf { it.free })
            assertTrue(taken.size in (seats.size * 19 / 100)..(seats.size * 70 / 100), "${taken.size} of ${seats.size}")
        }
    }

    @Test
    fun aSearchThatMakesNoSenseIsRefused() = bank { olena, _ ->
        suspend fun errors(from: String, to: String, on: LocalDate) = olena.search(from, to, "$on").fieldErrors().keys
        val today = LocalDate.now(kyiv)

        assertEquals(setOf("from", "to"), errors("NYC", "LAX", today))
        assertEquals(setOf("to"), errors("KYI", "KYI", today))
        assertEquals(setOf("on"), errors("KYI", "LVI", today.minusDays(1)))
        assertEquals(setOf("on"), errors("KYI", "LVI", today.plusDays(TicketsRules.DAYS_AHEAD + 1L)))
        assertEquals(setOf("on"), olena.search("KYI", "LVI", "soon").fieldErrors().keys)
        assertEquals(emptyList(), olena.trains(from = "UZH", to = "ZAP"))
        assertProblem(
            olena.call(HttpMethod.Get, "$TICKETS/plans/plane"),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
    }

    @Test
    fun seatsAreHeldPaidAndRefunded() = bank { olena, taras ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val train = olena.trains().first()
        val seats = olena.freeSeats(train, 2)
        val id = UUID.randomUUID().toString()

        val held = olena.hold(train, seats, id).read<OrderResponse>()
        assertEquals(OrderStatuses.HELD, held.status)
        assertTrue(assertNotNull(held.secondsLeft) in 590..600)
        assertEquals(seats.toSet(), held.tickets.map { it.seatId }.toSet())
        assertEquals(listOf(null, null), held.tickets.map { it.code })
        assertEquals(held.tickets.sumOf { it.priceMinor }, held.totalMinor)
        // Sent again, it is the same hold and not a longer one.
        assertEquals(id, olena.hold(train, seats, id).read<OrderResponse>().id)
        assertTrue(olena.taken(train).containsAll(seats))

        assertProblem(taras.payFor(id, card), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { olena.payFor(id, card).expect(HttpStatusCode.NoContent) }
        val paid = olena.ticketOrders().single()
        assertEquals(OrderStatuses.PAID to null, paid.status to paid.secondsLeft)
        assertEquals(2, paid.tickets.mapNotNull { it.code }.toSet().size)
        assertEquals(before - held.totalMinor, olena.balance())
        val line = olena.changes().transactions.last()
        assertEquals(
            listOf(TransactionKinds.CARD_PAYMENT, card.id, "transport"),
            listOf(line.kind, line.cardId, line.categoryKey),
        )
        assertEquals(train.event.title, line.title)
        assertEquals(emptyList(), taras.ticketOrders())
        assertProblem(olena.giveUp(id), HttpStatusCode.Conflict, TicketsApiErrorCodes.ALREADY_PAID)

        // The card is gone, the account isn't.
        olena.close(card).expect(HttpStatusCode.NoContent)
        assertProblem(taras.refund(id), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { olena.refund(id).expect(HttpStatusCode.NoContent) }
        val refunded = olena.ticketOrders().single()
        assertEquals(OrderStatuses.REFUNDED, refunded.status)
        assertEquals(listOf(null, null), refunded.tickets.map { it.code })
        assertEquals(before, olena.balance())
        assertEquals(TransactionKinds.REFUND, olena.changes().transactions.last().kind)
        assertEquals(emptySet(), olena.taken(train) intersect seats.toSet())
        assertProblem(olena.payFor(id, card), HttpStatusCode.Conflict, TicketsApiErrorCodes.ALREADY_REFUNDED)
    }

    @Test
    fun ofTwoPeopleOneGetsTheSeat() = bank { olena, taras ->
        val train = olena.trains().first()
        val (shared, other) = olena.freeSeats(train, 2)
        val answers = coroutineScope {
            listOf(olena, taras).map { async { it.hold(train, listOf(shared)) } }.awaitAll()
        }
        assertEquals(
            listOf(HttpStatusCode.OK, HttpStatusCode.Conflict),
            answers.map {
                it.status
            }.sortedBy { it.value },
        )

        // All or none, and what is gone is named.
        val loser = if (answers[0].status == HttpStatusCode.OK) taras else olena
        val refused = loser.hold(train, listOf(shared, other))
        assertEquals(HttpStatusCode.Conflict, refused.status)
        val problem = Json.decodeFromString<ProblemDetails>(refused.bodyAsText())
        assertEquals(TicketsApiErrorCodes.SEATS_TAKEN, problem.code)
        assertEquals(listOf(shared), problem.fieldErrors.map { it.field })
        assertTrue(other !in loser.taken(train))
        assertEquals(emptyList(), loser.ticketOrders())
    }

    @Test
    fun aNewHoldEndsTheOldOne() = bank { olena, taras ->
        val (first, second) = olena.trains()
        val seat = olena.freeSeats(first, 1)
        val old = olena.hold(first, seat).read<OrderResponse>().id
        val current = olena.hold(second, olena.freeSeats(second, 1)).read<OrderResponse>().id

        assertEquals(listOf(current), olena.ticketOrders().map { it.id })
        taras.hold(first, seat).expect(HttpStatusCode.OK)
        // A refused one leaves the current one as it is.
        assertEquals(HttpStatusCode.Conflict, olena.hold(first, seat).status)
        assertEquals(listOf(current), olena.ticketOrders().map { it.id })
        assertProblem(taras.giveUp(current), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { olena.giveUp(current).expect(HttpStatusCode.NoContent) }
        assertEquals(emptyList(), olena.ticketOrders())
        assertNotEquals(old, current)
    }

    @Test
    fun aHoldNobodyPaidForEnds() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val before = olena.balance()
        val train = olena.trains().first()
        val seats = olena.freeSeats(train, 1)
        val id = olena.hold(train, seats).read<OrderResponse>().id
        postgres.execute("UPDATE tickets_order SET held_until = 1")

        assertProblem(olena.payFor(id, card), HttpStatusCode.Conflict, TicketsApiErrorCodes.HOLD_OVER)
        assertEquals(emptyList(), olena.ticketOrders())
        withTimeout(10.seconds) { while (seats.single() in olena.taken(train)) delay(100.milliseconds) }
        assertProblem(olena.payFor(id, card), HttpStatusCode.Conflict, TicketsApiErrorCodes.HOLD_OVER)
        assertEquals(before, olena.balance())
    }

    @Test
    fun onlyAGoodCardPays() = bankWithDatabase { olena, taras, postgres ->
        val mine = olena.issuedCard(olena.opened("Main", "UAH"))
        val euros = olena.issuedCard(olena.opened("Euros", "EUR"))
        val his = taras.issuedCard(taras.opened("Main", "UAH"))
        val before = olena.changes().accounts.map { it.balanceMinor }
        val train = olena.trains().first()
        val id = olena.hold(train, olena.freeSeats(train, 1)).read<OrderResponse>().id

        listOf(euros.id, his.id, "${UUID.randomUUID()}").forEach {
            assertProblem(olena.payFor(id, it), HttpStatusCode.Conflict, TicketsApiErrorCodes.CARD_UNUSABLE)
        }
        olena.freeze(mine, isFrozen = true)
        assertProblem(olena.payFor(id, mine), HttpStatusCode.Conflict, TicketsApiErrorCodes.CARD_FROZEN)
        olena.freeze(mine, isFrozen = false)
        postgres.execute("UPDATE tickets_ticket SET amount_minor = 100000000000")
        assertProblem(olena.payFor(id, mine), HttpStatusCode.Conflict, TicketsApiErrorCodes.NOT_ENOUGH_MONEY)
        assertEquals(OrderStatuses.HELD, olena.ticketOrders().single().status)
        assertEquals(before, olena.changes().accounts.map { it.balanceMinor })
    }

    @Test
    fun onceTheTrainHasLeftNothingCanBeBoughtOrGivenBack() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val train = olena.trains().first()
        val (mine, other) = olena.freeSeats(train, 2)
        val id = olena.hold(train, listOf(mine)).read<OrderResponse>().id
        olena.payFor(id, card).expect(HttpStatusCode.NoContent)
        postgres.execute("UPDATE tickets_event SET starts_at = 1 WHERE id = '${train.event.id}'")

        assertProblem(olena.hold(train, listOf(other)), HttpStatusCode.Conflict, TicketsApiErrorCodes.EVENT_STARTED)
        assertProblem(olena.refund(id), HttpStatusCode.Conflict, TicketsApiErrorCodes.EVENT_STARTED)
        assertEquals(OrderStatuses.PAID, olena.ticketOrders().single().status)
    }

    @Test
    fun withoutAnAccountThereIsNoRefund() = bankWithDatabase { olena, _, postgres ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val train = olena.trains().first()
        val id = olena.hold(train, olena.freeSeats(train, 1)).read<OrderResponse>().id
        olena.payFor(id, card).expect(HttpStatusCode.NoContent)
        postgres.execute("UPDATE accounts_account SET closed_at = 1")
        assertProblem(olena.refund(id), HttpStatusCode.Conflict, TicketsApiErrorCodes.NO_ACCOUNT)
        assertEquals(OrderStatuses.PAID, olena.ticketOrders().single().status)
    }

    @Test
    fun aWrongChoiceOfSeatsIsRefused() = bank { olena, taras ->
        val train = olena.trains().first()
        val free = olena.freeSeats(train, TicketsRules.MAX_SEATS + 1)
        listOf(emptyList(), free, listOf(free[0], free[0]), listOf("9-999")).forEach { seats ->
            assertEquals(setOf("seatIds"), olena.hold(train, seats).fieldErrors().keys)
        }

        val id = olena.hold(train, free.take(1)).read<OrderResponse>().id
        listOf(olena.hold(train, free.takeLast(1), id), taras.hold(train, free.take(1), id)).forEach {
            assertProblem(it, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        }
    }

    @Test
    fun whoeverLooksAtTheSeatsHearsOfChanges() = bank { olena, taras ->
        val (train, another) = olena.trains()
        val seats = olena.freeSeats(train, 1)
        val socket = olena.connect()
        socket.nextText() // Listening.
        taras.hold(another, taras.freeSeats(another, 1)).expect(HttpStatusCode.OK)
        taras.hold(train, seats).expect(HttpStatusCode.OK)

        // She looked at this train only.
        assertEquals(TicketsSignal.seatsChanged(train.event.id), socket.nextText())
        olena.hold(train, olena.freeSeats(train, 1)).expect(HttpStatusCode.OK)
        assertEquals(
            setOf(TicketsSignal.CHANGED, TicketsSignal.seatsChanged(train.event.id)),
            setOf(socket.nextText(), socket.nextText()),
        )
        socket.close()
    }

    @Test
    fun simulatedPassengersMoveWhileSomebodyLooks() =
        bankWithDatabase(mapOf("PLAZA_TICKETS_STEP_SECONDS" to "1")) { olena, _, _ ->
            val train = olena.trains().first()
            val before = olena.taken(train)
            withTimeout(15.seconds) { while (olena.taken(train) == before) delay(200.milliseconds) }
        }

    @Test
    fun aFilmIsFoundAndItsSeatsAreSold() = bank { olena, taras ->
        val card = olena.issuedCard(olena.opened("Main", "UAH"))
        val answer = olena.call(HttpMethod.Get, "$TICKETS/films").read<FilmsResponse>()
        assertEquals(8 to "Europe/Kyiv", answer.films.size to answer.timeZone)
        answer.films.forEach { assertTrue(it.localTitles.containsKey("uk") && it.localDescriptions.containsKey("uk")) }

        // Every film is on tomorrow, and two people who ask at once see the same showings.
        answer.films.forEach { film ->
            val (first, second) = coroutineScope {
                listOf(olena, taras).map { async { it.showings(film.id) } }.awaitAll()
            }
            assertEquals(first, second)
            assertTrue(first.isNotEmpty(), film.id)
            assertEquals(first.map { it.event.startsAt }.sorted(), first.map { it.event.startsAt })
        }

        val film = answer.films.first()
        val showing = olena.showings(film.id).first()
        val details = assertNotNull(showing.event.film)
        assertEquals(EventKinds.FILM to film.title, showing.event.kind to showing.event.title)
        assertEquals(film.id to film.localTitles, details.filmId to details.localTitles)
        assertEquals(film.minutes * 60_000L, details.endsAt - showing.event.startsAt)
        assertEquals(listOf(SeatClasses.STANDARD, SeatClasses.COMFORT), showing.classes.map { it.seatClass })
        assertEquals(olena.plan(showing).seatIds().size - olena.taken(showing).size, showing.classes.sumOf { it.free })

        val seats = olena.freeSeats(showing, 2)
        val id = olena.hold(showing, seats).read<OrderResponse>().id
        olena.payFor(id, card).expect(HttpStatusCode.NoContent)
        val paid = olena.ticketOrders().single()
        assertEquals(details, paid.event.film)
        assertEquals(seats.toSet(), paid.tickets.map { "${it.section}-${it.row}-${it.number}" }.toSet())
        val line = olena.changes().transactions.last()
        assertEquals(film.title to "entertainment", line.title to line.categoryKey)
        olena.refund(id).expect(HttpStatusCode.NoContent)
        assertEquals(emptySet(), olena.taken(showing) intersect seats.toSet())
    }

    @Test
    fun showingsAreOnlyForTheNextDays() = bank { olena, _ ->
        suspend fun ask(day: String) = olena.call(HttpMethod.Get, "$TICKETS/films/quiet-orbit/showings?on=$day")
        val today = LocalDate.now(kyiv)
        listOf("${today.minusDays(1)}", "${today.plusDays(TicketsRules.CINEMA_DAYS.toLong())}", "soon").forEach {
            assertEquals(setOf("on"), ask(it).fieldErrors().keys)
        }
        ask("${today.plusDays(TicketsRules.CINEMA_DAYS - 1L)}").expect(HttpStatusCode.OK)
        assertProblem(
            olena.call(HttpMethod.Get, "$TICKETS/films/casablanca/showings?on=$today"),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
    }

    @Test
    fun noHallShowsTwoFilmsAtOnce() = bank { olena, _ ->
        val films = olena.call(HttpMethod.Get, "$TICKETS/films").read<FilmsResponse>().films
        films.flatMap { olena.showings(it.id) }.groupBy { it.event.film?.hall }.values.forEach { inOneHall ->
            inOneHall.sortedBy { it.event.startsAt }.zipWithNext { film, next ->
                assertTrue(
                    assertNotNull(film.event.film).endsAt < next.event.startsAt,
                    "${film.event} and ${next.event}",
                )
            }
        }
    }

    @Test
    fun aDeletedProfileFreesItsSeats() = bankWithDatabase { olena, taras, postgres ->
        val train = olena.trains().first()
        val seats = olena.freeSeats(train, 2)
        olena.hold(train, seats).expect(HttpStatusCode.OK)
        postgres.execute("DELETE FROM auth_user WHERE id = '${olena.id}'")
        taras.hold(train, seats).expect(HttpStatusCode.OK)
    }
}

private const val TICKETS = "/v1/tickets"
private val kyiv: ZoneId = ZoneId.of("Europe/Kyiv")

/** Every train of that day is still to leave, whatever the time is now. */
private fun tomorrow(): LocalDate = LocalDate.now(kyiv).plusDays(1)

private suspend fun Person.search(from: String, to: String, on: String): HttpResponse =
    call(HttpMethod.Get, "$TICKETS/trains?from=$from&to=$to&on=$on")

private suspend fun Person.trains(from: String = "KYI", to: String = "LVI"): List<OfferResponse> =
    search(from, to, "${tomorrow()}").read<TrainsResponse>().trains

private suspend fun Person.showings(filmId: String): List<OfferResponse> =
    call(HttpMethod.Get, "$TICKETS/films/$filmId/showings?on=${tomorrow()}").read<ShowingsResponse>().showings

private suspend fun Person.plan(offer: OfferResponse): PlanResponse =
    call(HttpMethod.Get, "$TICKETS/plans/${offer.event.planId}").read()

private fun PlanResponse.seatIds(): Set<String> = sections.flatMapTo(mutableSetOf()) { section ->
    layouts.single { it.id == section.layoutId }.seats.map(section::seatId)
}

private suspend fun Person.taken(offer: OfferResponse): Set<String> =
    call(HttpMethod.Get, "$TICKETS/events/${offer.event.id}/taken-seats").read<TakenSeatsResponse>().seatIds.toSet()

private suspend fun Person.freeSeats(offer: OfferResponse, count: Int): List<String> =
    (plan(offer).seatIds() - taken(offer)).take(count)

private suspend fun Person.hold(
    offer: OfferResponse,
    seatIds: List<String>,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$TICKETS/orders/$id", HoldRequest(offer.event.id, seatIds))

private suspend fun Person.ticketOrders(): List<OrderResponse> =
    call(HttpMethod.Get, "$TICKETS/orders").read<OrdersResponse>().orders

private suspend fun Person.payFor(id: String, card: CardResponse): HttpResponse = payFor(id, card.id)

private suspend fun Person.payFor(id: String, cardId: String): HttpResponse =
    call(HttpMethod.Put, "$TICKETS/orders/$id/paid", PayRequest(cardId))

private suspend fun Person.refund(id: String): HttpResponse = call(HttpMethod.Put, "$TICKETS/orders/$id/refunded")

private suspend fun Person.giveUp(id: String): HttpResponse = call(HttpMethod.Delete, "$TICKETS/orders/$id")

private suspend fun Person.freeze(card: CardResponse, isFrozen: Boolean) =
    call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(isFrozen))
        .expect(HttpStatusCode.NoContent)
