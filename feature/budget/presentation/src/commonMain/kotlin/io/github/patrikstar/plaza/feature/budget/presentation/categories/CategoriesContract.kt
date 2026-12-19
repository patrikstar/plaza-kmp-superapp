package io.github.patrikstar.plaza.feature.budget.presentation.categories

import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel

/** Every category, in the budget's order. */
public data class CategoriesUiState(
    val isLoading: Boolean = true,
    val categories: List<CategoryItem> = emptyList(),
)

/** [monthlyLimit] formatted; `null`: no limit. */
public data class CategoryItem(
    val id: Long,
    val label: CategoryLabel,
    val monthlyLimit: String?,
)

public sealed interface CategoriesIntent {
    public data class CategoryClicked(val categoryId: Long) : CategoriesIntent

    public data object AddCategoryClicked : CategoriesIntent

    public data object BackClicked : CategoriesIntent
}

public sealed interface CategoriesEffect
