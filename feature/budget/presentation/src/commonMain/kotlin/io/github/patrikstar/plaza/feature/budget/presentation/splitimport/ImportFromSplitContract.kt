package io.github.patrikstar.plaza.feature.budget.presentation.splitimport

import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption

/**
 * My shares of a Split group's expenses, to move into the budget (ADR-026). [items] are newest first; the ones not
 * imported yet start selected. When the group's currency isn't the budget's ([needsConversion]) the UI says the
 * shares are converted at today's rate on import.
 */
public data class ImportFromSplitUiState(
    val isLoading: Boolean = true,
    val groupName: String = "",
    val groupCurrencyCode: String = "",
    val budgetCurrencyCode: String = "",
    val items: List<ImportItem> = emptyList(),
    val categories: List<CategoryOption> = emptyList(),
    val selectedCategoryId: Long? = null,
) {
    val needsConversion: Boolean get() = groupCurrencyCode != budgetCurrencyCode
    val selectedCount: Int get() = items.count { it.isSelected && !it.isImported }
    val canImport: Boolean get() = !isLoading && selectedCount > 0 && selectedCategoryId != null
    val hasNothingToImport: Boolean get() = !isLoading && items.none { !it.isImported }
}

/** [myShare] formatted in the group's currency; an [isImported] item is shown, checked and disabled. */
public data class ImportItem(
    val expenseId: String,
    val title: String,
    val myShare: String,
    val isImported: Boolean,
    val isSelected: Boolean,
    /** The whole bank payment behind it is in the budget (ADR-054): not selected by itself, or it would count twice. */
    val isPaymentImported: Boolean = false,
)

public sealed interface ImportFromSplitIntent {
    public data class ItemToggled(val expenseId: String) : ImportFromSplitIntent

    public data class CategorySelected(val categoryId: Long) : ImportFromSplitIntent

    public data object ImportClicked : ImportFromSplitIntent

    public data object BackClicked : ImportFromSplitIntent
}

public sealed interface ImportFromSplitEffect {
    /** Shown once as a snackbar: "[count] expenses moved to the budget". */
    public data class Imported(val count: Int) : ImportFromSplitEffect
}
