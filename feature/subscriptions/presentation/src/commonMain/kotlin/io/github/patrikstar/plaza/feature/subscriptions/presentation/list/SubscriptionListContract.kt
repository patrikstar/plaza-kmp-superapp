package io.github.patrikstar.plaza.feature.subscriptions.presentation.list

import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionItem

/**
 * @property totals `null` until they are counted: the list doesn't wait for the rates.
 * @property soon payments that failed, then what is paid within a week, the next one first.
 * @property later all the others, in the same order.
 */
public data class SubscriptionListUiState(
    val isLoading: Boolean = true,
    val totals: TotalsUi? = null,
    val soon: List<SubscriptionItem> = emptyList(),
    val later: List<SubscriptionItem> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && soon.isEmpty() && later.isEmpty()
}

/**
 * Formatted.
 *
 * @property monthly one amount, or one for each currency when there was no exchange rate.
 * @property isConverted at today's rate, so not exact.
 */
public data class TotalsUi(val monthly: List<String>, val yearly: List<String>, val isConverted: Boolean)

public sealed interface SubscriptionListIntent {
    public data class SubscriptionClicked(val id: String) : SubscriptionListIntent
    public data object AddClicked : SubscriptionListIntent
    public data object BackClicked : SubscriptionListIntent
}

public sealed interface SubscriptionListEffect
