package io.github.patrikstar.plaza.feature.tickets.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** Tickets with a seat (ADR-056). The server sells them; the device has a complete copy of those I bought. */
public interface TicketsRepository {
    /** By name. Fails when they were never loaded and can't be now. */
    public fun observeCities(): Flow<List<City>>

    /** The direct trains that are still to leave on [day], where they leave; the first one first. */
    public suspend fun trains(fromCityId: String, toCityId: String, day: LocalDate): Outcome<List<Offer>>

    /** What is on at the cinema. */
    public suspend fun films(): Outcome<List<Film>>

    /** What [films] has found since the app was started; `null` for anything else. */
    public fun findFilm(filmId: String): Film?

    /** The showings that are still to begin on [day], where the cinema is; the first one first. */
    public suspend fun showings(filmId: String, day: LocalDate): Outcome<List<Offer>>

    /** What [trains] and [showings] have found since the app was started; `null` for anything else. */
    public fun findOffer(eventId: String): Offer?

    public suspend fun plan(planId: String): Outcome<SeatPlan>

    /**
     * The seats taken by anybody, me included; follows other people while it is collected. Fails only when they can't be
     * loaded to begin with.
     */
    public fun observeTakenSeats(eventId: String): Flow<Set<String>>

    /**
     * What I bought, also what I gave back; the last to begin first. Fails when it was never loaded and can't be now: "not
     * loaded" is never shown as "none".
     */
    public fun observeOrders(): Flow<List<TicketOrder>>

    /** The same as far as this device knows, without asking the server. */
    public fun observeKnownOrders(): Flow<List<TicketOrder>>

    /** The seats that wait for my payment; one order at most. */
    public fun observeHold(): Flow<TicketOrder?>

    /** Asks for my orders again. */
    public suspend fun refresh(): Outcome<Unit>

    /**
     * Holds all the seats or none, instead of what I held before. It can be repeated with the same [id] and seats. Fails with
     * [TicketsErrorCodes.SEATS_TAKEN] and [TicketsErrorCodes.EVENT_STARTED], among others.
     */
    public suspend fun hold(id: OrderId, eventId: String, seatIds: Set<String>): Outcome<Unit>

    /** Frees the seats I hold. It can be repeated. Fails with [TicketsErrorCodes.ALREADY_PAID], among others. */
    public suspend fun giveUp(id: OrderId): Outcome<Unit>

    /**
     * It can be repeated. Fails with [TicketsErrorCodes.HOLD_OVER], [TicketsErrorCodes.CARD_UNUSABLE],
     * [TicketsErrorCodes.CARD_FROZEN] and [TicketsErrorCodes.NOT_ENOUGH_MONEY], among others.
     */
    public suspend fun pay(id: OrderId, cardId: String): Outcome<Unit>

    /**
     * Gives all the tickets back. It can be repeated. Fails with [TicketsErrorCodes.EVENT_STARTED] and
     * [TicketsErrorCodes.NO_ACCOUNT], among others.
     */
    public suspend fun refund(id: OrderId): Outcome<Unit>
}
