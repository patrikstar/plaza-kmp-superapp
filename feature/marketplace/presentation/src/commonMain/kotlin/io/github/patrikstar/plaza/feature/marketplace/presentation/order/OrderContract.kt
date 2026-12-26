package io.github.patrikstar.plaza.feature.marketplace.presentation.order

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.MarketplaceDayUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.MomentUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrderStatusUi

/**
 * @property coverUrl `null` once the listing is gone.
 * @property deadline when the order ends by itself; `null` once it is over.
 * @property endedBy `null` until it is over.
 * @property parcel `null` when the two people meet.
 */
public data class OrderUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val price: String = "",
    val coverUrl: String? = null,
    val isMineToSell: Boolean = false,
    val personName: String = "",
    val status: OrderStatusUi = OrderStatusUi.Paid,
    val createdOn: MarketplaceDayUi? = null,
    val deadline: MarketplaceDayUi? = null,
    val endedBy: OrderEnderUi? = null,
    val parcel: ParcelUi? = null,
    val canHandOver: Boolean = false,
    val canCollect: Boolean = false,
    val canConfirmReceived: Boolean = false,
    val canCancel: Boolean = false,
)

public enum class OrderEnderUi { Buyer, Seller, Deadline, Delivery }

/**
 * @property lockerId printed on the locker.
 * @property steps its way so far, and what is still to come.
 * @property collectBy only while it waits in the locker.
 */
public data class ParcelUi(
    val number: String,
    val lockerId: String,
    val city: String,
    val address: String,
    val steps: List<ParcelStepUi>,
    val collectBy: MarketplaceDayUi? = null,
)

/** @property at `null` for one that is still to come. */
public data class ParcelStepUi(val kind: ParcelStepKindUi, val at: MomentUi?)

public enum class ParcelStepKindUi { Accepted, InTransit, Ready, Collected }

public sealed interface OrderIntent {
    public data object HandOverClicked : OrderIntent

    /** I stand in front of the locker. */
    public data object CollectClicked : OrderIntent
    public data object ReceivedClicked : OrderIntent
    public data object ReceivedConfirmed : OrderIntent
    public data object CancelClicked : OrderIntent
    public data object CancelConfirmed : OrderIntent
    public data object ListingClicked : OrderIntent

    /** @property text to start from, in the user's language. */
    public data class WriteClicked(val text: String) : OrderIntent
    public data object BackClicked : OrderIntent
}

public sealed interface OrderEffect

public sealed interface OrderDialog : ScreenDialog.FeatureDialog {
    /** The money goes to the seller, and can't come back. */
    public data class ConfirmReceived(val price: String, val personName: String) : OrderDialog

    public data class ConfirmCancel(val isMineToSell: Boolean) : OrderDialog

    /** The other person was faster; the screen already shows how the order is now. */
    public data object MovedOn : OrderDialog
}
