package io.github.patrikstar.plaza.feature.split.presentation.settleup

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.presentation.details.PersonUi

/**
 * The "Settle up" sheet: records that [from] paid [to] (simulated, ADR-020). [amount] starts with what settles their
 * debt in the group's plan, if any. [from] and [to] are `null` only while loading.
 */
public data class SettleUpUiState(
    val isLoading: Boolean = true,
    val from: PersonUi? = null,
    val to: PersonUi? = null,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    val canSave: Boolean = false,
)

public sealed interface SettleUpIntent {
    public data class AmountChanged(val amount: String) : SettleUpIntent
    public data object SaveClicked : SettleUpIntent
    public data object CloseClicked : SettleUpIntent
}

public sealed interface SettleUpEffect
