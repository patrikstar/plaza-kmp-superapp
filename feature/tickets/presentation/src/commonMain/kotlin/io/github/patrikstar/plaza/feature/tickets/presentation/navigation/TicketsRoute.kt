package io.github.patrikstar.plaza.feature.tickets.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/** Public and sealed for the SwiftUI app, like the other features' routes (ADR-008). */
public sealed interface TicketsRoute : Route {
    /** The start screen: trains or films, and what I have already. */
    public data object Search : TicketsRoute

    /** @property day ISO 8601, where the train leaves. */
    public data class Trains(val fromCityId: String, val toCityId: String, val day: String) : TicketsRoute

    /** A film and when it is shown. */
    public data class Film(val filmId: String) : TicketsRoute

    /** The plan of an event found by a search. */
    public data class Seats(val eventId: String) : TicketsRoute

    /** Paying for the seats I hold. */
    public data class Checkout(val orderId: String) : TicketsRoute

    public data object MyTickets : TicketsRoute

    /** The tickets of an order with their QR codes. */
    public data class Order(val orderId: String) : TicketsRoute
}
