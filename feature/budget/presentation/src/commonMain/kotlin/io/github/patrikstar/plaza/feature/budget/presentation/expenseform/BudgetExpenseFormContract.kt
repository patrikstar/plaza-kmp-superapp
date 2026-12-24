package io.github.patrikstar.plaza.feature.budget.presentation.expenseform

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.presentation.BudgetTitleError
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption
import io.github.patrikstar.plaza.feature.budget.presentation.NAME_MAX_LENGTH

/**
 * Field errors appear only after the user touched the field or tried to save, so an empty form doesn't open in red;
 * [canSave] reflects the real validity from the start. [year], [month] and [day] are the expense's date, formatted
 * by the UI.
 */
public data class BudgetExpenseFormUiState(
    val isLoading: Boolean = true,
    /** Editing an existing expense: the UI shows "Edit expense" and offers Delete. */
    val isEditing: Boolean = false,
    val title: String = "",
    val titleError: BudgetTitleError? = null,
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

public sealed interface BudgetExpenseFormIntent {
    public data class TitleChanged(val title: String) : BudgetExpenseFormIntent

    public data class AmountChanged(val amount: String) : BudgetExpenseFormIntent

    public data class CategorySelected(val categoryId: Long) : BudgetExpenseFormIntent

    public data object SaveClicked : BudgetExpenseFormIntent

    public data object CloseClicked : BudgetExpenseFormIntent

    /** Asks first: opens [BudgetExpenseFormDialog.ConfirmDelete]. */
    public data object DeleteClicked : BudgetExpenseFormIntent

    /** The confirm button of [BudgetExpenseFormDialog.ConfirmDelete]; closes the dialog. */
    public data object DeleteConfirmed : BudgetExpenseFormIntent
}

public sealed interface BudgetExpenseFormDialog : ScreenDialog.FeatureDialog {
    public data object ConfirmDelete : BudgetExpenseFormDialog
}

public sealed interface BudgetExpenseFormEffect
