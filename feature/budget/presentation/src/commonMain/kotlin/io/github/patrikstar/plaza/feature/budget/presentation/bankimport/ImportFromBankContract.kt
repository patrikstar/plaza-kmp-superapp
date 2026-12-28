package io.github.patrikstar.plaza.feature.budget.presentation.bankimport

import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel

/**
 * Card payments of the last 30 days, to move into the budget (ADR-029). [items] are newest first; the ones not
 * imported yet start selected. Each goes into the category of what it bought ([ImportPaymentItem.category]). When a
 * payment's currency isn't the budget's ([needsConversion]) the UI says it is converted at today's rate on import.
 */
public data class ImportFromBankUiState(
    val isLoading: Boolean = true,
    val budgetCurrencyCode: String = "",
    val items: List<ImportPaymentItem> = emptyList(),
    val needsConversion: Boolean = false,
) {
    val selectedCount: Int get() = items.count { it.isSelected && !it.isImported }
    val canImport: Boolean get() = !isLoading && selectedCount > 0
    val hasNothingToImport: Boolean get() = !isLoading && items.none { !it.isImported }
}

/**
 * [amount] formatted in the payment's currency; [day] and [month] (`1..12`) its date; an [isImported] item is shown,
 * checked and disabled.
 */
public data class ImportPaymentItem(
    val paymentId: String,
    val merchant: String,
    val amount: String,
    val cardLast4: String,
    val day: Int,
    val month: Int,
    val category: CategoryLabel,
    val isImported: Boolean,
    val isSelected: Boolean,
    /** My share of it is in the budget, from Split (ADR-054): not selected by itself, or it would count twice. */
    val isShareImported: Boolean = false,
)

public sealed interface ImportFromBankIntent {
    public data class ItemToggled(val paymentId: String) : ImportFromBankIntent

    public data object ImportClicked : ImportFromBankIntent

    public data object BackClicked : ImportFromBankIntent
}

public sealed interface ImportFromBankEffect {
    /** Shown once as a snackbar: "[count] expenses moved to the budget". */
    public data class Imported(val count: Int) : ImportFromBankEffect
}
