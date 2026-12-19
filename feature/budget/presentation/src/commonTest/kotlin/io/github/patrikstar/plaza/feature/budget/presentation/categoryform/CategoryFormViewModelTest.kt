package io.github.patrikstar.plaza.feature.budget.presentation.categoryform

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.budget.presentation.TitleError
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.presentation.testing.FakeBudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.testing.GROCERIES
import io.github.patrikstar.plaza.feature.budget.presentation.testing.Home
import io.github.patrikstar.plaza.feature.budget.presentation.testing.uah
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoryFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeBudgetRepository()
    private val navigator = Navigator(Home)

    private fun open(route: BudgetRoute.CategoryForm): CategoryFormViewModel {
        navigator.navigate(BudgetRoute.Categories)
        navigator.navigate(route)
        return CategoryFormViewModel(route, repository, navigator)
    }

    @Test
    fun aNewCategoryNeedsANameButNoLimit() {
        val viewModel = open(BudgetRoute.AddCategory)
        assertFalse(viewModel.state.value.canSave)

        viewModel.onIntent(CategoryFormIntent.NameChanged("Pets"))
        assertTrue(viewModel.state.value.canSave)
        viewModel.onIntent(CategoryFormIntent.SaveClicked)

        assertEquals(listOf<Pair<String, Money?>>("Pets" to null), repository.addedCategories)
        assertEquals(BudgetRoute.Categories, navigator.current)
    }

    @Test
    fun aPresetShowsItsLimitAndCanOnlyChangeIt() {
        val viewModel = open(BudgetRoute.EditCategory(GROCERIES.id.value))
        assertEquals("groceries", viewModel.state.value.presetKey)
        assertEquals("1000", viewModel.state.value.limit)
        assertFalse(viewModel.state.value.canRename)

        viewModel.onIntent(CategoryFormIntent.NameChanged("Food"))
        viewModel.onIntent(CategoryFormIntent.LimitChanged("1500"))
        viewModel.onIntent(CategoryFormIntent.SaveClicked)

        assertEquals(
            listOf<Triple<CategoryId, String, Money?>>(Triple(GROCERIES.id, "", uah(1_500_00))),
            repository.updatedCategories,
        )
    }

    @Test
    fun anInvalidLimitIsShownAndNotSaved() {
        val viewModel = open(BudgetRoute.AddCategory)

        viewModel.onIntent(CategoryFormIntent.LimitChanged("0"))
        viewModel.onIntent(CategoryFormIntent.SaveClicked)

        assertEquals(AmountInputError.NotPositive, viewModel.state.value.limitError)
        assertEquals(TitleError.Required, viewModel.state.value.nameError)
        assertTrue(repository.addedCategories.isEmpty())
    }
}
