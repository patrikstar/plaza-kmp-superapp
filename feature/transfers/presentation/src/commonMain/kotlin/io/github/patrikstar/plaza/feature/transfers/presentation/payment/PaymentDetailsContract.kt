package io.github.patrikstar.plaza.feature.transfers.presentation.payment

/**
 * A payment to another person (ADR-030); [status] follows the recipient's bank while the screen is open. Times are
 * local; [settledAt] is `null` while pending.
 */
public data class PaymentDetailsUiState(
    val isLoading: Boolean = true,
    val status: PaymentStatusUi = PaymentStatusUi.Pending,
    val amount: String = "",
    val recipientName: String = "",
    val recipientAccount: String = "",
    val fromAccountName: String = "",
    val purpose: String? = null,
    val sentAt: LocalTimeUi? = null,
    val settledAt: LocalTimeUi? = null,
    /** It can become an expense of a group in Split (ADR-054). */
    val canSplit: Boolean = false,
    /** The group it is an expense of, `null` while it is in none. */
    val splitGroupName: String? = null,
)

public enum class PaymentStatusUi {
    Pending,

    /** It waits until a purchase is over (ADR-050). */
    Held,
    Completed,

    /** The account was closed: the money is back on the account. */
    RejectedAccountClosed,

    /** It was held for a purchase that didn't happen: the money is back on the account. */
    Returned,
}

/** A date and time to show; [month] `1..12`. */
public data class LocalTimeUi(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
)

public sealed interface PaymentDetailsIntent {
    public data object DoneClicked : PaymentDetailsIntent

    /** To the choice of a group, or to the group it is in. */
    public data object SplitClicked : PaymentDetailsIntent
}

public sealed interface PaymentDetailsEffect
