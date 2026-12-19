package io.github.patrikstar.plaza.feature.budget.presentation.expenseform

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption
import io.github.patrikstar.plaza.feature.budget.presentation.NAME_MAX_LENGTH
import io.github.patrikstar.plaza.feature.budget.presentation.TitleError

/**
 * Field errors appear only after the user touched the field or tried to save, so an empty form doesn't open in red;
 * [canSave] reflects the real validity from the start. [year], [month] and [day] are the expense's date, formatted
 * by the UI.
 */
public data class ExpenseFormUiState(
    val isLoading: Boolean = true,
    /** Editing an existing expense: the UI shows "Edit expense" and offers Delete. */
    val isEditing: Boolean = false,
    val title: String = "",
    val titleError: TitleError? = null,
    val titleMaxLength: Int = NAME_MAX_LENGTH,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    val categories: List<CategoryOption> = emptyList(),
    val selectedCategoryId: Long? = null,
    val year: Int = 0,
    val month: Int = 0,
    val day: Int = 0,
    val canSave: Boolean = false,
)

public sealed interface ExpenseFormIntent {
    public data class TitleChanged(val title: String) : ExpenseFormIntent

    public data class AmountChanged(val amount: String) : ExpenseFormIntent

    public data class CategorySelected(val categoryId: Long) : ExpenseFormIntent

    public data object SaveClicked : ExpenseFormIntent

    public data object CloseClicked : ExpenseFormIntent

    /** Asks first: opens [ExpenseFormDialog.ConfirmDelete]. */
    public data object DeleteClicked : ExpenseFormIntent

    /** The confirm button of [ExpenseFormDialog.ConfirmDelete]; closes the dialog. */
    public data object DeleteConfirmed : ExpenseFormIntent
}

public sealed interface ExpenseFormDialog : ScreenDialog.FeatureDialog {
    public data object ConfirmDelete : ExpenseFormDialog
}

public sealed interface ExpenseFormEffect
