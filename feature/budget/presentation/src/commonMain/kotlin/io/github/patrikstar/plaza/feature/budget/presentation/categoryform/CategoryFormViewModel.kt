package io.github.patrikstar.plaza.feature.budget.presentation.categoryform

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.validateTitle
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/** Adds a custom category ([BudgetRoute.AddCategory]) or edits one's name and limit ([BudgetRoute.EditCategory]). */
public class CategoryFormViewModel internal constructor(
    @InjectedParam private val route: BudgetRoute.CategoryForm,
    private val repository: BudgetRepository,
    private val navigator: Navigator,
) : MviViewModel<CategoryFormUiState, CategoryFormIntent, CategoryFormEffect>(
    CategoryFormUiState(isEditing = route is BudgetRoute.EditCategory),
) {

    private val editedId: CategoryId? = (route as? BudgetRoute.EditCategory)?.let { CategoryId(it.categoryId) }

    private var currency: Currency? = null
    private var nameTouched = false
    private var limitTouched = false
    private var isSaving = false

    init {
        combine(repository.observeCurrency(), repository.observeCategories()) { currency, categories ->
            currency to editedId?.let { id -> categories.firstOrNull { it.id == id } }
        }.take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { (currency, edited) ->
                if (editedId != null && edited == null) showNotFound() else show(currency, edited)
            },
        )
    }

    override fun onIntent(intent: CategoryFormIntent) {
        when (intent) {
            is CategoryFormIntent.NameChanged -> if (currentState.canRename) {
                nameTouched = true
                updateForm { copy(name = intent.name) }
            }
            is CategoryFormIntent.LimitChanged -> {
                limitTouched = true
                updateForm { copy(limit = intent.limit) }
            }
            CategoryFormIntent.SaveClicked -> save()
            CategoryFormIntent.CloseClicked -> navigator.back()
        }
    }

    private fun show(currency: Currency, edited: BudgetCategory?) {
        this.currency = currency
        nameTouched = edited != null
        limitTouched = edited != null
        updateForm {
            copy(
                isLoading = false,
                presetKey = edited?.preset?.key,
                name = edited?.name.orEmpty(),
                limit = edited?.monthlyLimit?.let(AmountParser::toInput).orEmpty(),
                currencyCode = currency.code,
            )
        }
    }

    private fun save() {
        if (isSaving || currentState.isLoading) return
        val limit = parsedLimit()
        if (limit is LimitInput.Invalid || nameError() != null) {
            nameTouched = true
            limitTouched = true
            updateForm { this }
            return
        }
        val monthlyLimit = (limit as LimitInput.Valid).money
        val name = currentState.name.trim()
        isSaving = true
        launchWithLoading {
            try {
                val outcome: Outcome<Any> = editedId?.let { repository.updateCategory(it, name, monthlyLimit) }
                    ?: repository.addCategory(name, monthlyLimit)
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

    private sealed interface LimitInput {
        data class Valid(val money: Money?) : LimitInput

        data class Invalid(val error: AmountInputError) : LimitInput
    }

    /** An empty field is no limit, not a mistake. */
    private fun parsedLimit(): LimitInput {
        val currency = currency ?: return LimitInput.Invalid(AmountInputError.Required)
        if (currentState.limit.isBlank()) return LimitInput.Valid(null)
        return when (val parsed = AmountParser.parse(currentState.limit, currency)) {
            is AmountParseResult.Valid -> LimitInput.Valid(parsed.money)
            is AmountParseResult.Invalid -> LimitInput.Invalid(parsed.error)
        }
    }

    private fun nameError() = if (currentState.canRename) validateTitle(currentState.name) else null

    private fun updateForm(change: CategoryFormUiState.() -> CategoryFormUiState) {
        reduce { change() }
        val limit = parsedLimit()
        val nameError = nameError()
        reduce {
            copy(
                nameError = nameError.takeIf { nameTouched },
                limitError = (limit as? LimitInput.Invalid)?.error?.takeIf { limitTouched },
                canSave = !isLoading && nameError == null && limit is LimitInput.Valid,
            )
        }
    }
}
