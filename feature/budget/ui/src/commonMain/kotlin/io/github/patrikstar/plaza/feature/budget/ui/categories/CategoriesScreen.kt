package io.github.patrikstar.plaza.feature.budget.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoriesIntent
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoriesUiState
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoriesViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.categories.CategoryItem
import io.github.patrikstar.plaza.feature.budget.ui.displayName
import io.github.patrikstar.plaza.feature.budget.ui.month.ColorDot
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_add
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_edit
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_limit
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_no_limit
import io.github.patrikstar.plaza.feature.budget.ui.resources.categories_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun CategoriesRoute(
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CategoriesScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun CategoriesScreen(
    state: CategoriesUiState,
    onIntent: (CategoriesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.categories_title),
        modifier = modifier,
        onBack = { onIntent(CategoriesIntent.BackClicked) },
        actionBar = if (!state.isLoading) {
            {
                PlazaButton(
                    text = stringResource(Res.string.categories_add),
                    onClick = { onIntent(CategoriesIntent.AddCategoryClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.categories_loading), contentPadding) {
                repeat(5) { SkeletonCard(SkeletonRowLines) }
            }
            return@PlazaScreenScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            items(state.categories, key = { it.id }) { category ->
                CategoryRowItem(category, onClick = { onIntent(CategoriesIntent.CategoryClicked(category.id)) })
            }
        }
    }
}

@Composable
private fun CategoryRowItem(category: CategoryItem, onClick: () -> Unit) {
    val limit = category.monthlyLimit?.let { stringResource(Res.string.categories_limit, it) }
        ?: stringResource(Res.string.categories_no_limit)
    PlazaListRow(
        title = category.label.displayName(),
        subtitle = limit,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.categories_edit),
        trailing = { ColorDot(category.label) },
    )
}

private val previewState = CategoriesUiState(
    isLoading = false,
    categories = listOf(
        CategoryItem(1, CategoryLabel("groceries", "Groceries", 0), "₴ 6 000,00"),
        CategoryItem(2, CategoryLabel("dining", "Dining out", 1), "₴ 2 000,00"),
        CategoryItem(3, CategoryLabel("transport", "Transport", 2), null),
        CategoryItem(9, CategoryLabel(null, "Pets", 0), null),
    ),
)

@Preview
@Composable
private fun CategoriesDarkPreview() {
    PlazaTheme(darkTheme = true) { CategoriesScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CategoriesLightPreview() {
    PlazaTheme(darkTheme = false) { CategoriesScreen(state = previewState, onIntent = {}) }
}
