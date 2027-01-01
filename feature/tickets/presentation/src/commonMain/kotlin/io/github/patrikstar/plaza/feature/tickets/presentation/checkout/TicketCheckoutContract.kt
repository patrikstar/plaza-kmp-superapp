package io.github.patrikstar.plaza.feature.tickets.presentation.checkout

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi

/**
 * @property total formatted.
 * @property currencyCode only a card in this currency can pay.
 * @property secondsLeft to pay.
 */
public data class TicketCheckoutUiState(
    val isLoading: Boolean = true,
    val event: EventUi? = null,
    val tickets: List<TicketUi> = emptyList(),
    val total: String = "",
    val currencyCode: String = "",
    val secondsLeft: Int = 0,
    val cards: List<PayingCardItem> = emptyList(),
    val cardId: String? = null,
)

/** @property number masked. @property name what I call it. */
public data class PayingCardItem(val id: String, val number: String, val name: String?)

public sealed interface TicketCheckoutIntent {
    public data class CardSelected(val cardId: String) : TicketCheckoutIntent
    public data object PayClicked : TicketCheckoutIntent
    public data object BackClicked : TicketCheckoutIntent
    public data object LeaveConfirmed : TicketCheckoutIntent

    /** [TicketCheckoutDialog.TimeOver] was read. */
    public data object TimeOverConfirmed : TicketCheckoutIntent
}

public sealed interface TicketCheckoutEffect

public sealed interface TicketCheckoutDialog : ScreenDialog.FeatureDialog {
    /** Leaving gives the seats up. */
    public data object ConfirmLeave : TicketCheckoutDialog

    /** The seats are free again: there is nothing to do here any more. */
    public data object TimeOver : TicketCheckoutDialog
    public data object NotEnoughMoney : TicketCheckoutDialog
    public data object CardFrozen : TicketCheckoutDialog

    /** The card is gone since the screen was opened. */
    public data object CardUnusable : TicketCheckoutDialog
}
