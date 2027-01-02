package io.github.patrikstar.plaza.feature.tickets.presentation.order

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi

/** @property total formatted. @property canRefund it hasn't begun yet. */
public data class TicketOrderUiState(
    val isLoading: Boolean = true,
    val event: EventUi? = null,
    val tickets: List<TicketUi> = emptyList(),
    val total: String = "",
    val status: TicketOrderStatusUi = TicketOrderStatusUi.Coming,
    val canRefund: Boolean = false,
)

public enum class TicketOrderStatusUi { Coming, Past, Refunded }

public sealed interface TicketOrderIntent {
    public data object RefundClicked : TicketOrderIntent
    public data object RefundConfirmed : TicketOrderIntent
    public data object BackClicked : TicketOrderIntent
}

public sealed interface TicketOrderEffect

public sealed interface TicketOrderDialog : ScreenDialog.FeatureDialog {
    /** @property total what comes back. */
    public data class ConfirmRefund(val total: String) : TicketOrderDialog

    /** It has begun meanwhile. */
    public data object TooLate : TicketOrderDialog

    /** There is no open account in [currencyCode] to give the money back to. */
    public data class NoAccount(val currencyCode: String) : TicketOrderDialog
}
