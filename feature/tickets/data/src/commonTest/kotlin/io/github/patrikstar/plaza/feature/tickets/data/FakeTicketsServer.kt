package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ClassOfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmGenres
import io.github.patrikstar.plaza.feature.tickets.contract.FilmResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PosterMotifs
import io.github.patrikstar.plaza.feature.tickets.contract.PosterResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SeatResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.contract.TrainResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onSubscription

internal val startsAt = Instant.parse("2027-01-03T04:45:00Z")

internal val event = EventResponse(
    id = "101-2027-01-03",
    kind = EventKinds.TRAIN,
    title = "Train 101 Kyiv – Lviv",
    startsAt = startsAt.toEpochMilliseconds(),
    timeZone = "Europe/Kyiv",
    planId = "day",
    train = TrainResponse("101", "KYI", "LVI", Instant.parse("2027-01-03T10:40:00Z").toEpochMilliseconds()),
)

internal val showing = EventResponse(
    id = "orbit-2027-01-03",
    kind = EventKinds.FILM,
    title = "Quiet Orbit",
    startsAt = startsAt.toEpochMilliseconds(),
    timeZone = "Europe/Kyiv",
    planId = "hall",
    film = ShowingResponse(
        filmId = "orbit",
        localTitles = mapOf("uk" to "Тиха орбіта"),
        hall = "2",
        endsAt = Instant.parse("2027-01-03T06:49:00Z").toEpochMilliseconds(),
    ),
)

internal fun order(id: String, status: String, vararg seatIds: String) = OrderResponse(
    id = id,
    event = event,
    status = status,
    tickets = seatIds.map {
        TicketResponse(
            seatId = it,
            section = "1",
            number = it.substringAfter('-'),
            seatClass = SeatClasses.SECOND,
            priceMinor = 649_00,
            code = if (status == OrderStatuses.PAID) "code$it" else null,
        )
    },
    totalMinor = 649_00L * seatIds.size,
    currency = "UAH",
    secondsLeft = if (status == OrderStatuses.HELD) 600 else null,
)

/** Keeps orders like the server. With a [failure] everything fails. */
internal class FakeTicketsServer : TicketsServer {
    var failure: String? = null

    /** Only for my orders. */
    var ordersFailure: String? = null
    val orders = LinkedHashMap<String, OrderResponse>()
    var taken = listOf("1-1")
    var planRequests = 0
    val orderSignals = MutableSharedFlow<Unit>()
    val seatSignals = MutableSharedFlow<Unit>()

    private fun <T> answer(value: () -> T): Outcome<T> = refused(failure) ?: Outcome.Success(value())

    private fun refused(code: String?): Outcome.Failure? = code?.let { Outcome.Failure(AppError(it)) }

    override suspend fun cities() = answer {
        CitiesResponse(
            listOf(
                CityResponse("LVI", "Lviv", mapOf("uk" to "Львів"), "Europe/Kyiv"),
                CityResponse("KYI", "Kyiv", mapOf("uk" to "Київ"), "Europe/Kyiv"),
            ),
        )
    }

    override suspend fun trains(from: String, to: String, day: String) = answer {
        TrainsResponse(listOf(OfferResponse(event, listOf(ClassOfferResponse("sleeper", 649_00, "UAH", free = 3)))))
    }

    override suspend fun films() = answer {
        fun film(id: String, genre: String, motif: String) = FilmResponse(
            id = id,
            title = "Quiet Orbit",
            localTitles = mapOf("uk" to "Тиха орбіта"),
            description = "A voice in space.",
            localDescriptions = emptyMap(),
            genre = genre,
            minutes = 124,
            minAge = 12,
            poster = PosterResponse(motif, topColor = "#1B1F4B", bottomColor = "#0000FF"),
        )
        FilmsResponse(
            listOf(film("orbit", FilmGenres.SCIENCE_FICTION, PosterMotifs.PLANET), film("new", "opera", "violin")),
            timeZone = "Europe/Kyiv",
        )
    }

    override suspend fun showings(filmId: String, day: String) = answer {
        ShowingsResponse(
            listOf(OfferResponse(showing, listOf(ClassOfferResponse(SeatClasses.COMFORT, 300_00, "UAH", free = 3)))),
        )
    }

    override suspend fun plan(id: String) = answer {
        planRequests++
        PlanResponse(
            id = id,
            sections = listOf(SectionResponse("1", "1", "l"), SectionResponse("2", "2", "l")),
            layouts = listOf(
                LayoutResponse(
                    id = "l",
                    width = 30,
                    height = 10,
                    seats = listOf(SeatResponse("7", SeatClasses.UPPER_BERTH, 1, 2, 3, 4)),
                    shapes = listOf(ShapeResponse(ShapeKinds.WALL, 0, 0, 1, 9), ShapeResponse("stage", 0, 0, 1, 1)),
                ),
            ),
        )
    }

    override suspend fun takenSeats(eventId: String) = answer { TakenSeatsResponse(taken) }

    override suspend fun orders() = refused(ordersFailure) ?: answer { OrdersResponse(orders.values.toList()) }

    override suspend fun hold(id: String, request: HoldRequest): Outcome<OrderResponse> {
        if (request.seatIds.any { it in taken }) return Outcome.Failure(AppError(TicketsApiErrorCodes.SEATS_TAKEN))
        return answer {
            order(id, OrderStatuses.HELD, *request.seatIds.toTypedArray()).also { orders[id] = it }
        }
    }

    override suspend fun giveUp(id: String): Outcome<Unit> {
        if (orders[id]?.status ==
            OrderStatuses.PAID
        ) {
            return Outcome.Failure(AppError(TicketsApiErrorCodes.ALREADY_PAID))
        }
        return answer { orders.remove(id) }
    }

    override suspend fun pay(id: String, cardId: String): Outcome<Unit> {
        val held = orders[id] ?: return Outcome.Failure(AppError(TicketsApiErrorCodes.HOLD_OVER))
        return answer { orders[id] = order(id, OrderStatuses.PAID, *held.tickets.map { it.seatId }.toTypedArray()) }
    }

    override suspend fun refund(id: String): Outcome<Unit> =
        answer { orders[id] = orders.getValue(id).copy(status = OrderStatuses.REFUNDED) }

    override suspend fun listen(onChange: suspend () -> Unit) =
        orderSignals.onSubscription { emit(Unit) }.collect { onChange() }

    override suspend fun listenForSeats(eventId: String, onChange: suspend () -> Unit) =
        seatSignals.onSubscription { emit(Unit) }.collect { onChange() }
}
