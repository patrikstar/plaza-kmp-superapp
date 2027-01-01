package io.github.patrikstar.plaza.feature.tickets.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsMiniApp
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.ic_tickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.tickets_title

/** The icon of tickets on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val ticketsMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = TicketsMiniApp.ID,
    title = Res.string.tickets_title,
    icon = Res.drawable.ic_tickets,
    tint = PlazaTint.Mint,
)
