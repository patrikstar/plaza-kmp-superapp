package io.github.patrikstar.plaza.feature.budget.presentation.categoryform

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.presentation.BudgetTitleError
import io.github.patrikstar.plaza.feature.budget.presentation.NAME_MAX_LENGTH

/**
 * A preset category ([presetKey] set) keeps its localized name: only the limit is editable. An empty [limit] means no
 * limit. Errors appear only after the field was touched or Save was tried.
 */
public data class CategoryFormUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val presetKey: String? = null,
    val name: String = "",
    val nameError: BudgetTitleError? = null,
    val nameMaxLength: Int = NAME_MAX_LENGTH,
    val limit: String = "",
    val limitError: AmountInputError? = null,
    val currencyCode: String = "",
    val canSave: Boolean = false,
) {
    val canRename: Boolean get() = presetKey == null
}

public sealed interface CategoryFormIntent {
    public data class NameChanged(val name: String) : CategoryFormIntent

    public data class LimitChanged(val limit: String) : CategoryFormIntent

    public data object SaveClicked : CategoryFormIntent

    public data object CloseClicked : CategoryFormIntent
}

public sealed interface CategoryFormEffect
