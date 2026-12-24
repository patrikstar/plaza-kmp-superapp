package io.github.patrikstar.plaza.feature.budget.presentation.expenseform

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpense
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseId
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.toOption
import io.github.patrikstar.plaza.feature.budget.presentation.validateTitle
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/**
 * The expense sheet (ADR-018, ADR-026): adds an expense dated today ([BudgetRoute.AddExpense]) or edits and deletes
 * one ([BudgetRoute.EditExpense]), which keeps its date. A snapshot taken when the sheet opens, like Split's form.
 */
public class BudgetExpenseFormViewModel internal constructor(
    @InjectedParam private val route: BudgetRoute.ExpenseForm,
    private val repository: BudgetRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<BudgetExpenseFormUiState, BudgetExpenseFormIntent, BudgetExpenseFormEffect>(
    BudgetExpenseFormUiState(isEditing = route is BudgetRoute.EditExpense),
) {

    private val editedId: BudgetExpenseId? = (route as? BudgetRoute.EditExpense)?.let { BudgetExpenseId(it.expenseId) }

    private class Snapshot(val currency: Currency, val categories: List<BudgetCategory>, val edited: BudgetExpense?)

    private var currency: Currency? = null
    private var date: LocalDate = today()
    private var titleTouched = false
    private var amountTouched = false
    private var isSaving = false

    init {
        val edited: Flow<BudgetExpense?> = editedId?.let(repository::observeExpense) ?: flowOf(null)
        combine(repository.observeCurrency(), repository.observeCategories(), edited) { currency, categories, expense ->
            Snapshot(currency, categories, expense)
        }.take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { snapshot ->
                if (editedId != null && snapshot.edited == null) showNotFound() else show(snapshot)
            },
        )
    }

    override fun onIntent(intent: BudgetExpenseFormIntent) {
        when (intent) {
            is BudgetExpenseFormIntent.TitleChanged -> {
                titleTouched = true
                updateForm { copy(title = intent.title) }
            }
            is BudgetExpenseFormIntent.AmountChanged -> {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            is BudgetExpenseFormIntent.CategorySelected -> if (currentState.categories.any {
                    it.id == intent.categoryId
                }
            ) {
                updateForm { copy(selectedCategoryId = intent.categoryId) }
            }
            BudgetExpenseFormIntent.SaveClicked -> save()
            BudgetExpenseFormIntent.CloseClicked -> navigator.back()
            BudgetExpenseFormIntent.DeleteClicked -> if (editedId != null && !currentState.isLoading) {
                showDialog(BudgetExpenseFormDialog.ConfirmDelete)
            }
            BudgetExpenseFormIntent.DeleteConfirmed -> delete()
        }
    }

    private fun show(snapshot: Snapshot) {
        currency = snapshot.currency
        val edited = snapshot.edited
        edited?.let { date = it.date }
        // An existing expense is valid already: its errors show at once if the user breaks it.
        titleTouched = edited != null
        amountTouched = edited != null
        updateForm {
            copy(
                isLoading = false,
                title = edited?.title.orEmpty(),
                amount = edited?.amount?.let(AmountParser::toInput).orEmpty(),
                currencyCode = snapshot.currency.code,
                categories = snapshot.categories.map { it.toOption() },
                // A new expense starts in the first category: one tap less for the most common case.
                selectedCategoryId = edited?.categoryId?.value ?: snapshot.categories.firstOrNull()?.id?.value,
                year = date.year,
                month = date.month.number,
                day = date.day,
            )
        }
    }

    private fun save() {
        if (isSaving || currentState.isLoading) return
        val draft = validDraftOrNull()
        if (draft == null) {
            titleTouched = true
            amountTouched = true
            updateForm { this }
            return
        }
        isSaving = true
        launchWithLoading {
            try {
                val outcome: Outcome<Any> = editedId?.let { repository.updateExpense(it, draft) }
                    ?: repository.addExpense(draft)
                outcome
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        val wasDeleted = error.code == CommonErrorCodes.NOT_FOUND
                        if (wasDeleted) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
            }
        }
    }

    private fun delete() {
        dismiss<BudgetExpenseFormDialog.ConfirmDelete>()
        val id = editedId ?: return
        launchWithLoading {
            repository.deleteExpense(id)
                .onSuccess { navigator.back() }
                .onError(::showError)
        }
    }

    private fun validDraftOrNull(): BudgetExpenseDraft? {
        val state = currentState
        val currency = currency ?: return null
        val amount = (AmountParser.parse(state.amount, currency) as? AmountParseResult.Valid)?.money ?: return null
        val categoryId = state.selectedCategoryId ?: return null
        if (validateTitle(state.title) != null) return null
        return BudgetExpenseDraft(CategoryId(categoryId), state.title.trim(), amount, date)
    }

    /** Applies [change], then recomputes the errors the user may already see and whether Save is enabled. */
    private fun updateForm(change: BudgetExpenseFormUiState.() -> BudgetExpenseFormUiState) {
        reduce { change() }
        val parsed = currency?.let { AmountParser.parse(currentState.amount, it) }
        reduce {
            copy(
                titleError = validateTitle(title).takeIf { titleTouched },
                amountError = (parsed as? AmountParseResult.Invalid)?.error?.takeIf { amountTouched },
                canSave = !isLoading && validDraftOrNull() != null,
            )
        }
    }
}
