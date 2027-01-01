package io.github.patrikstar.plaza.feature.tickets.presentation.order

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi

/** @property total formatted. @property canRefund it hasn't begun yet. */
public data class OrderUiState(
    val isLoading: Boolean = true,
    val event: EventUi? = null,
    val tickets: List<TicketUi> = emptyList(),
    val total: String = "",
    val status: OrderStatusUi = OrderStatusUi.Coming,
    val canRefund: Boolean = false,
)

public enum class OrderStatusUi { Coming, Past, Refunded }

public sealed interface OrderIntent {
    public data object RefundClicked : OrderIntent
    public data object RefundConfirmed : OrderIntent
    public data object BackClicked : OrderIntent
}

public sealed interface OrderEffect

public sealed interface OrderDialog : ScreenDialog.FeatureDialog {
    /** @property total what comes back. */
    public data class ConfirmRefund(val total: String) : OrderDialog

    /** It has begun meanwhile. */
    public data object TooLate : OrderDialog

    /** There is no open account in [currencyCode] to give the money back to. */
    public data class NoAccount(val currencyCode: String) : OrderDialog
}
