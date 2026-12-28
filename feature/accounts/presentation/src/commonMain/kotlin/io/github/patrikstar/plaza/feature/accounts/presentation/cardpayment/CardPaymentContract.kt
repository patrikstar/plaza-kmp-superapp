package io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment

import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem

/**
 * What a card paid (ADR-054). [amount] is formatted without a sign; [hour] and [minute] are local time.
 *
 * @property splitGroupName the group in Split it is an expense of, `null` while it is in none.
 */
public data class CardPaymentUiState(
    val isLoading: Boolean = true,
    val merchant: String = "",
    val amount: String = "",
    val cardLast4: String = "",
    val day: HistoryItem.DayHeader? = null,
    val hour: Int = 0,
    val minute: Int = 0,
    val splitGroupName: String? = null,
)

public sealed interface CardPaymentIntent {
    /** To the choice of a group, or to the group it is in. */
    public data object SplitClicked : CardPaymentIntent

    public data object CloseClicked : CardPaymentIntent
}

public sealed interface CardPaymentEffect
