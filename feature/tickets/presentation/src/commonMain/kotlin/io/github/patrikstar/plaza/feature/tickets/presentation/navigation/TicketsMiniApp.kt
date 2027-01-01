package io.github.patrikstar.plaza.feature.tickets.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** Tickets among the mini-apps (ADR-022, ADR-056). [ID] is also the key of its appearance in `ticketsMiniAppAppearance`. */
public object TicketsMiniApp : MiniApp {
    public const val ID: String = "tickets"

    override val id: String = ID
    override val entryRoute: Route = TicketsRoute.Search
    override val order: Int = 57
}
