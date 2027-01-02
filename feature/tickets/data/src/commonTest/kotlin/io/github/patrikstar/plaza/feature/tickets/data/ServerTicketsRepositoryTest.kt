package io.github.patrikstar.plaza.feature.tickets.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.domain.FilmGenre
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.PlanArea
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShapeKind
import io.github.patrikstar.plaza.feature.tickets.domain.Poster
import io.github.patrikstar.plaza.feature.tickets.domain.PosterMotif
import io.github.patrikstar.plaza.feature.tickets.domain.SeatClass
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class ServerTicketsRepositoryTest {
    private val database = inMemoryDatabase()
    private val userId = MutableStateFlow<String?>("me")
    private val server = FakeTicketsServer()
    private val now = Instant.parse("2027-01-01T12:00:00Z")
    private val repository = ServerTicketsRepository(
        server = server,
        dao = database.ticketsDao(),
        transactions = database.transactions(),
        currentUser = object : CurrentUser {
            override val id = userId
        },
        now = Now { now },
    )
    private val mine = OrderId("mine")

    @AfterTest
    fun close() = database.close()

    @Test
    fun boughtTicketsOpenWithoutAConnection() = runTest {
        server.failure = ClientErrorCodes.NO_CONNECTION
        assertFailsWith<Exception>("Not loaded isn't none") { repository.observeOrders().first() }
        assertEquals(emptyList(), repository.observeKnownOrders().first())

        server.failure = null
        server.orders["a"] = order("a", OrderStatuses.PAID, "1-10", "1-2")
        server.orders["b"] = order("b", "of a newer server", "1-5")
        repository.observeCities().first()
        repository.observeOrders().first()
        server.failure = ClientErrorCodes.NO_CONNECTION

        val order = repository.observeOrders().first().single()
        assertEquals(OrderStatus.Paid, order.status)
        assertEquals(Money(1_298_00, Currency.UAH), order.total)
        assertEquals(listOf("10", "2"), order.tickets.map { it.number }, "In the server's order")
        assertEquals("plaza://tickets/code1-10", order.tickets.first().qrText)
        assertEquals(startsAt, order.event.startsAt)
        assertEquals("Львів", order.event.train?.to?.localNames?.get("uk"))
        assertEquals(listOf("Kyiv", "Lviv"), repository.observeCities().first().map { it.name })
    }

    @Test
    fun aFilmTicketOpensWithoutAConnection() = runTest {
        val seat = order("film", OrderStatuses.PAID, "2-5-12").tickets.single()
        server.orders["film"] = order("film", OrderStatuses.PAID)
            .copy(event = showing, tickets = listOf(seat.copy(row = "5", seatClass = SeatClasses.STANDARD)))
        repository.observeOrders().first()
        server.failure = ClientErrorCodes.NO_CONNECTION

        val order = repository.observeOrders().first().single()
        assertNull(order.event.train)
        assertEquals("2", order.event.film?.hall)
        assertEquals("Тиха орбіта", order.event.film?.localTitles?.get("uk"))
        assertEquals(Instant.parse("2027-01-03T06:49:00Z"), order.event.endsAt)
        assertEquals("5" to SeatClass.Standard, order.tickets.single().let { it.row to it.seatClass })
    }

    @Test
    fun filmsAndShowingsAreFoundAgain() = runTest {
        assertNull(repository.findFilm("orbit"))
        val (orbit, ofANewerServer) = repository.films().getOrThrow()
        assertEquals(orbit, repository.findFilm("orbit"))
        assertEquals(Poster(PosterMotif.Planet, topColor = 0x1B1F4B, bottomColor = 0x0000FF), orbit.poster)
        assertEquals("Europe/Kyiv", orbit.timeZone.id)
        assertEquals(FilmGenre.Other to PosterMotif.None, ofANewerServer.genre to ofANewerServer.poster.motif)

        val offer = repository.showings("orbit", LocalDate(2027, 1, 3)).getOrThrow().single()
        assertEquals(SeatClass.Comfort, offer.classes.single().seatClass)
        assertEquals(offer, repository.findOffer(showing.id))
    }

    @Test
    fun aHoldIsNotKeptOnTheDevice() = runTest {
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()

        val hold = assertNotNull(repository.observeHold().first())
        assertEquals(OrderStatus.Held to now + 10.minutes, hold.status to hold.payUntil)
        repository.refresh().getOrThrow()
        assertEquals(emptyList(), repository.observeKnownOrders().first())
        assertEquals(mine, repository.observeHold().first()?.id)

        repository.giveUp(mine).getOrThrow()
        assertNull(repository.observeHold().first())
    }

    @Test
    fun aPaidOrderIsNoLongerHeld() = runTest {
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()
        repository.pay(mine, "card").getOrThrow()

        assertNull(repository.observeHold().first())
        assertEquals(OrderStatus.Paid, repository.observeKnownOrders().first().single().status)

        repository.refund(mine).getOrThrow()
        assertEquals(OrderStatus.Refunded, repository.observeKnownOrders().first().single().status)
    }

    @Test
    fun aPaymentIsDoneAlsoWhenTheOrderCannotBeLoaded() = runTest {
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()
        server.ordersFailure = ClientErrorCodes.NO_CONNECTION

        assertIs<Outcome.Success<Unit>>(repository.pay(mine, "card"))
        assertNull(repository.observeHold().first())
    }

    @Test
    fun aHoldThatIsOverIsGone() = runTest {
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()
        server.orders.clear()

        val refused = assertIs<Outcome.Failure>(repository.pay(mine, "card"))
        assertEquals(TicketsErrorCodes.HOLD_OVER, refused.error.code)
        assertNull(repository.observeHold().first())
    }

    @Test
    fun seatsPaidOnAnotherDeviceAreNotGivenUp() = runTest {
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()
        server.orders["mine"] = order("mine", OrderStatuses.PAID, "1-2")

        val refused = assertIs<Outcome.Failure>(repository.giveUp(mine))
        assertEquals(TicketsErrorCodes.ALREADY_PAID, refused.error.code)
        assertEquals(OrderStatus.Paid, repository.observeKnownOrders().first().single().status)
        assertNull(repository.observeHold().first())
    }

    @Test
    fun takenSeatsFollowTheServer() = runTest {
        repository.observeTakenSeats(event.id).test {
            assertEquals(setOf("1-1"), awaitItem())

            server.seatSignals.subscriptionCount.first { it > 0 }
            server.taken = listOf("1-1", "1-2")
            server.seatSignals.emit(Unit)
            assertEquals(setOf("1-1", "1-2"), awaitItem())

            // Without a signal: the refusal itself says that what is shown is old.
            server.taken = listOf("1-3")
            val refused = assertIs<Outcome.Failure>(repository.hold(mine, event.id, setOf("1-3")))
            assertEquals(TicketsErrorCodes.SEATS_TAKEN, refused.error.code)
            assertEquals(setOf("1-3"), awaitItem())
        }
    }

    @Test
    fun takenSeatsThatCannotBeLoadedAreAnError() = runTest {
        server.failure = ClientErrorCodes.NO_CONNECTION
        assertFailsWith<Exception> { repository.observeTakenSeats(event.id).first() }
    }

    @Test
    fun aPlanIsAskedForOnce() = runTest {
        val plan = repository.plan("day").getOrThrow()
        assertEquals(plan, repository.plan("day").getOrThrow())
        assertEquals(1, server.planRequests)

        assertEquals(listOf("1-7", "2-7"), plan.sections.flatMap { it.seats }.map { it.id })
        val section = plan.sections.first()
        assertEquals(
            SeatClass.UpperBerth to PlanArea(1, 2, 3, 4),
            section.seats.single().let {
                it.seatClass to it.area
            },
        )
        assertEquals(listOf(PlanShapeKind.Wall), section.shapes.map { it.kind }, "An unknown shape is left out")
    }

    @Test
    fun aFoundTrainIsRemembered() = runTest {
        assertNull(repository.findOffer(event.id))
        repository.observeCities().first()

        val found = repository.trains("KYI", "LVI", LocalDate(2027, 1, 3)).getOrThrow().single()

        assertEquals(found, repository.findOffer(event.id))
        assertEquals(SeatClass.Other, found.classes.single().seatClass)
        assertEquals("Kyiv", found.event.train?.from?.name)
    }

    @Test
    fun theServersSignalRefreshesAndSigningOutForgets() = runTest {
        val running = backgroundScope.launch { repository.run() }
        server.orderSignals.subscriptionCount.first { it > 0 }
        repository.hold(mine, event.id, setOf("1-2")).getOrThrow()
        server.orders["a"] = order("a", OrderStatuses.PAID, "1-4")
        server.orderSignals.emit(Unit)
        assertEquals("a", repository.observeKnownOrders().first { it.isNotEmpty() }.single().id.value)
        assertEquals(mine, repository.observeHold().first()?.id)

        running.cancel()
        running.join()
        assertNull(repository.observeHold().first())
    }

    @Test
    fun anAnswerAfterSigningOutIsNotSaved() = runTest {
        userId.value = null
        server.orders["a"] = order("a", OrderStatuses.PAID, "1-4")
        repository.refresh().getOrThrow()
        assertEquals(emptyList(), repository.observeKnownOrders().first())
    }

    @Test
    fun theCodesAreTheServers() {
        assertEquals(
            listOf(
                TicketsApiErrorCodes.SEATS_TAKEN,
                TicketsApiErrorCodes.EVENT_STARTED,
                TicketsApiErrorCodes.HOLD_OVER,
                TicketsApiErrorCodes.ALREADY_PAID,
                TicketsApiErrorCodes.CARD_UNUSABLE,
                TicketsApiErrorCodes.CARD_FROZEN,
                TicketsApiErrorCodes.NOT_ENOUGH_MONEY,
                TicketsApiErrorCodes.NO_ACCOUNT,
            ),
            listOf(
                TicketsErrorCodes.SEATS_TAKEN,
                TicketsErrorCodes.EVENT_STARTED,
                TicketsErrorCodes.HOLD_OVER,
                TicketsErrorCodes.ALREADY_PAID,
                TicketsErrorCodes.CARD_UNUSABLE,
                TicketsErrorCodes.CARD_FROZEN,
                TicketsErrorCodes.NOT_ENOUGH_MONEY,
                TicketsErrorCodes.NO_ACCOUNT,
            ),
        )
    }
}
