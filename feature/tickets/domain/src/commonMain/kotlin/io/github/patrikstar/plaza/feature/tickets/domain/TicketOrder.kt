package io.github.patrikstar.plaza.feature.tickets.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlin.time.Instant

@JvmInline
public value class OrderId(public val value: String)

/**
 * 1 to [TicketRules.MAX_SEATS] seats of one event (ADR-056).
 *
 * @property payUntil by this device's clock; only while it is [OrderStatus.Held].
 */
public data class TicketOrder(
    val id: OrderId,
    val event: TicketEvent,
    val status: OrderStatus,
    val tickets: List<Ticket>,
    val total: Money,
    val payUntil: Instant? = null,
)

public enum class OrderStatus { Held, Paid, Refunded }

/**
 * @property section such as the number of a carriage or a hall.
 * @property row of the seat, in a hall.
 * @property qrText what its QR code says; only while it is paid.
 */
public data class Ticket(
    val seatId: String,
    val section: String,
    val number: String,
    val seatClass: SeatClass,
    val price: Money,
    val qrText: String?,
    val row: String? = null,
)

/** The server checks the same. */
public object TicketRules {
    public const val MAX_SEATS: Int = 4

    /** How far ahead tickets for trains are sold. */
    public const val DAYS_AHEAD: Int = 30

    /** On how many days there are showings, today included. */
    public const val CINEMA_DAYS: Int = 7
}

/** Codes of `AppError` that only tickets have; the server's. */
public object TicketsErrorCodes {
    /** Somebody was faster; nothing is held. */
    public const val SEATS_TAKEN: String = "tickets.seats_taken"

    /** It is too late to buy or to give back. */
    public const val EVENT_STARTED: String = "tickets.event_started"

    /** The time to pay is over, and the seats are free again. */
    public const val HOLD_OVER: String = "tickets.hold_over"
    public const val ALREADY_PAID: String = "tickets.already_paid"

    /** It is closed, or in another currency. */
    public const val CARD_UNUSABLE: String = "tickets.card_unusable"
    public const val CARD_FROZEN: String = "tickets.card_frozen"
    public const val NOT_ENOUGH_MONEY: String = "tickets.not_enough_money"

    /** No open account in the order's currency to give the money back to. */
    public const val NO_ACCOUNT: String = "tickets.no_account"
}
