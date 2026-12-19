package io.github.patrikstar.plaza.feature.budget.presentation.categories

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.toLabel

/** The budget's categories and their monthly limits. */
public class CategoriesViewModel internal constructor(
    repository: BudgetRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<CategoriesUiState, CategoriesIntent, CategoriesEffect>(CategoriesUiState()) {

    init {
        repository.observeCategories().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { categories ->
                reduce {
                    CategoriesUiState(
                        isLoading = false,
                        categories = categories.map { category ->
                            CategoryItem(
                                id = category.id.value,
                                label = category.toLabel(),
                                monthlyLimit = category.monthlyLimit?.let(moneyFormatter::formatAbsolute),
                            )
                        },
                    )
                }
            },
        )
    }

    override fun onIntent(intent: CategoriesIntent) {
        when (intent) {
            is CategoriesIntent.CategoryClicked -> if (currentState.categories.any { it.id == intent.categoryId }) {
                navigator.navigate(BudgetRoute.EditCategory(intent.categoryId))
            }
            CategoriesIntent.AddCategoryClicked -> navigator.navigate(BudgetRoute.AddCategory)
            CategoriesIntent.BackClicked -> navigator.back()
        }
    }
}
