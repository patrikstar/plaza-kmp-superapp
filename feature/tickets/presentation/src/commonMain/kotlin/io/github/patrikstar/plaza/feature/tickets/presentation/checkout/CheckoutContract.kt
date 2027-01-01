package io.github.patrikstar.plaza.feature.tickets.presentation.checkout

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi

/**
 * @property total formatted.
 * @property currencyCode only a card in this currency can pay.
 * @property secondsLeft to pay.
 */
public data class CheckoutUiState(
    val isLoading: Boolean = true,
    val event: EventUi? = null,
    val tickets: List<TicketUi> = emptyList(),
    val total: String = "",
    val currencyCode: String = "",
    val secondsLeft: Int = 0,
    val cards: List<CardItem> = emptyList(),
    val cardId: String? = null,
)

/** @property number masked. @property name what I call it. */
public data class CardItem(val id: String, val number: String, val name: String?)

public sealed interface CheckoutIntent {
    public data class CardSelected(val cardId: String) : CheckoutIntent
    public data object PayClicked : CheckoutIntent
    public data object BackClicked : CheckoutIntent
    public data object LeaveConfirmed : CheckoutIntent

    /** [CheckoutDialog.TimeOver] was read. */
    public data object TimeOverConfirmed : CheckoutIntent
}

public sealed interface CheckoutEffect

public sealed interface CheckoutDialog : ScreenDialog.FeatureDialog {
    /** Leaving gives the seats up. */
    public data object ConfirmLeave : CheckoutDialog

    /** The seats are free again: there is nothing to do here any more. */
    public data object TimeOver : CheckoutDialog
    public data object NotEnoughMoney : CheckoutDialog
    public data object CardFrozen : CheckoutDialog

    /** The card is gone since the screen was opened. */
    public data object CardUnusable : CheckoutDialog
}
