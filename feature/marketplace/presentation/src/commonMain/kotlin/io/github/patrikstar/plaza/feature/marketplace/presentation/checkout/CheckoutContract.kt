package io.github.patrikstar.plaza.feature.marketplace.presentation.checkout

/**
 * @property city where the seller would meet me.
 * @property lockers what the search has found; [locker] is always among them, so the choice stays in sight.
 * @property haveLockersFailed they couldn't be loaded.
 */
public data class CheckoutUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val price: String = "",
    val coverUrl: String = "",
    val sellerName: String = "",
    val city: String = "",
    val way: DeliveryWayUi = DeliveryWayUi.Meeting,
    val searchText: String = "",
    val lockers: List<LockerUi> = emptyList(),
    val locker: LockerUi? = null,
    val areLockersLoading: Boolean = false,
    val haveLockersFailed: Boolean = false,
) {
    val canPay: Boolean get() = !isLoading && (way == DeliveryWayUi.Meeting || locker != null)
}

public enum class DeliveryWayUi { Meeting, Locker }

/** @property id printed on the locker. */
public data class LockerUi(val id: String, val city: String, val address: String)

public sealed interface CheckoutIntent {
    public data class WaySelected(val way: DeliveryWayUi) : CheckoutIntent
    public data class SearchTextChanged(val text: String) : CheckoutIntent
    public data class LockerSelected(val locker: LockerUi) : CheckoutIntent
    public data object LockersRetried : CheckoutIntent
    public data object PayClicked : CheckoutIntent
    public data object BackClicked : CheckoutIntent
}

public sealed interface CheckoutEffect
