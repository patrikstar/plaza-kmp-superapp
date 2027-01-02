package io.github.patrikstar.plaza.feature.tickets.contract

import io.ktor.resources.Resource
import kotlinx.serialization.SerialName

/** Tickets with a seat (ADR-056); every route needs an access token. */
@Resource("/v1/tickets")
public class TicketsApi {

    /** `GET` → [CitiesResponse]: where trains go. */
    @Resource("cities")
    public class Cities(public val parent: TicketsApi = TicketsApi())

    /**
     * `GET` → [TrainsResponse]: the direct trains that are still to leave [from] for [to] on one day.
     *
     * @property from a city's id, like [to].
     * @property day ISO 8601, where the train leaves; from today on, [TicketsRules.DAYS_AHEAD] days at most.
     */
    @Resource("trains")
    public class Trains(
        public val from: String,
        public val to: String,
        @SerialName("on") public val day: String,
        public val parent: TicketsApi = TicketsApi(),
    )

    /** `GET` → [FilmsResponse]: what is on at the cinema. */
    @Resource("films")
    public class Films(public val parent: TicketsApi = TicketsApi())

    /**
     * `GET` → [ShowingsResponse]: the showings of a film that are still to begin on one day.
     *
     * @property day ISO 8601, where the cinema is; from today on, [TicketsRules.CINEMA_DAYS] days in all.
     */
    @Resource("films/{id}/showings")
    public class Showings(
        public val id: String,
        @SerialName("on") public val day: String,
        public val parent: TicketsApi = TicketsApi(),
    )

    /** `GET` → [PlanResponse]. It never changes under its id, so it can be kept. */
    @Resource("plans/{id}")
    public class Plan(public val id: String, public val parent: TicketsApi = TicketsApi())

    /**
     * `GET` → [TakenSeatsResponse]. Whoever asks gets [TicketsSignal.seatsChanged] for the next
     * [TicketsRules.WATCHING_MINUTES] minutes; asking again begins them anew.
     */
    @Resource("events/{id}/taken-seats")
    public class TakenSeats(public val id: String, public val parent: TicketsApi = TicketsApi())

    /** `GET` → [OrdersResponse]: mine, those that are held, paid and refunded. */
    @Resource("orders")
    public class Orders(public val parent: TicketsApi = TicketsApi())

    /**
     * - `PUT` [HoldRequest] → [OrderResponse]: holds all the seats for [TicketsRules.HOLD_MINUTES] minutes, or none. The app
     *   makes the [id], a UUID, so it can be repeated; other seats need another id. What I held before is free again.
     *   Refused with [TicketsApiErrorCodes.SEATS_TAKEN] and [TicketsApiErrorCodes.EVENT_STARTED].
     * - `DELETE` → 204: gives up seats that are held. It can be repeated. Refused with [TicketsApiErrorCodes.ALREADY_PAID].
     */
    @Resource("orders/{id}")
    public class Order(public val id: String, public val parent: TicketsApi = TicketsApi()) {

        /**
         * `PUT` [PayRequest] → 204: pays from a card. It can be repeated.
         * Refused with [TicketsApiErrorCodes.HOLD_OVER], [TicketsApiErrorCodes.CARD_UNUSABLE],
         * [TicketsApiErrorCodes.CARD_FROZEN] and [TicketsApiErrorCodes.NOT_ENOUGH_MONEY].
         */
        @Resource("paid")
        public class Paid(public val parent: Order)

        /**
         * `PUT` → 204: gives all the tickets back before the event begins. It can be repeated.
         * Refused with [TicketsApiErrorCodes.EVENT_STARTED] and [TicketsApiErrorCodes.NO_ACCOUNT].
         */
        @Resource("refunded")
        public class Refunded(public val parent: Order)
    }
}

/** Text frames the server sends through the live connection (ADR-035) that belong to tickets. */
public object TicketsSignal {
    /** One of my orders is new, has changed or is gone: ask for [TicketsApi.Orders]. */
    public const val CHANGED: String = """{"type":"tickets_changed"}"""

    /** The `type` of [seatsChanged]; its `eventId` says where. */
    public const val SEATS_CHANGED_TYPE: String = "tickets_seats_changed"

    /** Seats of an event I look at were taken or are free again: ask for [TicketsApi.TakenSeats]. */
    public fun seatsChanged(eventId: String): String = """{"type":"$SEATS_CHANGED_TYPE","eventId":"$eventId"}"""
}

/** Values of `code` that only tickets answer with. */
public object TicketsApiErrorCodes {
    /** Somebody was faster. Each seat that is gone is the `field` of one of the field errors, with this same code. */
    public const val SEATS_TAKEN: String = "tickets.seats_taken"

    /** It is too late to buy or to give back. */
    public const val EVENT_STARTED: String = "tickets.event_started"

    /** The time to pay is over, and the seats are free again. */
    public const val HOLD_OVER: String = "tickets.hold_over"

    /** It can only be refunded now. */
    public const val ALREADY_PAID: String = "tickets.already_paid"

    /** The tickets were given back. */
    public const val ALREADY_REFUNDED: String = "tickets.already_refunded"

    /** The card isn't mine, it is closed, or its account is in another currency. */
    public const val CARD_UNUSABLE: String = "tickets.card_unusable"
    public const val CARD_FROZEN: String = "tickets.card_frozen"
    public const val NOT_ENOUGH_MONEY: String = "tickets.not_enough_money"

    /** There is no open account in the order's currency to give the money back to. */
    public const val NO_ACCOUNT: String = "tickets.no_account"
}

/** What the server accepts. */
public object TicketsRules {
    public const val MAX_SEATS: Int = 4
    public const val HOLD_MINUTES: Int = 10

    /** How far ahead tickets for trains are sold. */
    public const val DAYS_AHEAD: Int = 30

    /** On how many days there are showings, today included. */
    public const val CINEMA_DAYS: Int = 7
    public const val WATCHING_MINUTES: Int = 10

    /** What [TicketResponse.code] is in a QR code. */
    public const val CODE_PREFIX: String = "plaza://tickets/"
}
