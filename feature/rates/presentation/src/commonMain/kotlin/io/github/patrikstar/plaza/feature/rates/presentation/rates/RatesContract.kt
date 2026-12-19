package io.github.patrikstar.plaza.feature.rates.presentation.rates

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError

/**
 * [amountInput] is what the user typed in [baseCode]; every row shows it converted. While it's invalid
 * ([amountError]) the rows show only the rates.
 */
public data class RatesUiState(
    val isLoading: Boolean = true,
    val baseCode: String = "",
    val amountInput: String = DEFAULT_AMOUNT,
    val amountError: AmountInputError? = null,
    val rows: List<RateRow> = emptyList(),
    val isStale: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    public companion object {
        public const val DEFAULT_AMOUNT: String = "100"
    }
}

/**
 * One quote currency: [rate] is plain decimal text ("48.498") for "1 EUR = 48.498 UAH"; [converted] is the typed
 * amount in [code], formatted, or `null` when there is no valid amount or it's too large to convert.
 */
public data class RateRow(
    val code: String,
    val rate: String,
    val converted: String?,
)

public sealed interface RatesIntent {
    public data class AmountChanged(val text: String) : RatesIntent

    public data object BaseClicked : RatesIntent

    public data object RefreshPulled : RatesIntent

    public data object BackClicked : RatesIntent
}

public sealed interface RatesEffect
