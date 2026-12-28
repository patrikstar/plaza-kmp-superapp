package io.github.patrikstar.plaza.feature.budget.ui.splitimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.effect.ObserveEffects
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitEffect
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitIntent
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitUiState
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportFromSplitViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.ImportItem
import io.github.patrikstar.plaza.feature.budget.ui.categoryChips
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.ic_budget
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_already_imported
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_button
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_category
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_conversion_note
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_done
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_my_shares
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_nothing_body
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_nothing_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_payment_imported
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_title
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Also opened from Split's "Move to Budget" (ADR-026), so it's a full screen rather than a sheet. */
@Composable
public fun ImportFromSplitRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: ImportFromSplitViewModel = koinViewModel(key = groupId) { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is ImportFromSplitEffect.Imported ->
                snackbarHostState.showSnackbar(getPluralString(Res.plurals.import_done, effect.count, effect.count))
        }
    }
    ImportFromSplitScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ImportFromSplitScreen(
    state: ImportFromSplitUiState,
    onIntent: (ImportFromSplitIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    PlazaScreenScaffold(
        title = state.groupName.ifEmpty { stringResource(Res.string.import_title) },
        modifier = modifier,
        onBack = { onIntent(ImportFromSplitIntent.BackClicked) },
        snackbarHostState = snackbarHostState,
        actionBar = if (state.canImport) {
            {
                PlazaButton(
                    text = pluralStringResource(Res.plurals.import_button, state.selectedCount, state.selectedCount),
                    onClick = { onIntent(ImportFromSplitIntent.ImportClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.import_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.hasNothingToImport && state.items.isEmpty() -> StateMessage(
                title = stringResource(Res.string.import_nothing_title),
                body = stringResource(Res.string.import_nothing_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_budget),
            )
            else -> ImportContent(state, onIntent, contentPadding)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportContent(
    state: ImportFromSplitUiState,
    onIntent: (ImportFromSplitIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = contentPadding.calculateBottomPadding(),
        ),
    ) {
        if (state.needsConversion) {
            item(key = "conversion") {
                Text(
                    text = stringResource(
                        Res.string.import_conversion_note,
                        state.groupCurrencyCode,
                        state.budgetCurrencyCode,
                    ),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.statusWarning,
                    modifier = Modifier.padding(vertical = PlazaSpacing.xs),
                )
            }
        }
        sectionHeader(key = "category-header") { stringResource(Res.string.import_category) }
        item(key = "categories") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                categoryChips(state.categories, state.selectedCategoryId) {
                    onIntent(ImportFromSplitIntent.CategorySelected(it))
                }
            }
        }
        sectionHeader(key = "shares-header") { stringResource(Res.string.import_my_shares) }
        items(state.items, key = { it.expenseId }) { item ->
            ImportItemRow(item, onToggle = { onIntent(ImportFromSplitIntent.ItemToggled(item.expenseId)) })
        }
        if (state.hasNothingToImport) {
            item(key = "nothing") {
                Text(
                    text = stringResource(Res.string.import_nothing_body),
                    style = PlazaTheme.typography.body,
                    color = PlazaTheme.colors.textSecondary,
                    modifier = Modifier.padding(vertical = PlazaSpacing.sm),
                )
            }
        }
    }
}

/** The whole row toggles, like Split's participant rows; an imported item stays checked and disabled. */
@Composable
private fun ImportItemRow(item: ImportItem, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = item.isSelected,
                enabled = !item.isImported,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
    ) {
        Checkbox(checked = item.isSelected, onCheckedChange = null, enabled = !item.isImported)
        Spacer(Modifier.width(PlazaSpacing.sm))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = PlazaTheme.typography.body)
            val note = when {
                item.isImported -> Res.string.import_already_imported
                item.isPaymentImported -> Res.string.import_payment_imported
                else -> null
            }
            if (note != null) {
                Text(
                    text = stringResource(note),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
        }
        Text(item.myShare, style = PlazaTheme.typography.amountRow)
    }
}

private val previewState = ImportFromSplitUiState(
    isLoading = false,
    groupName = "Berlin",
    groupCurrencyCode = "EUR",
    budgetCurrencyCode = "UAH",
    items = listOf(
        ImportItem("e1", "Hotel", "€ 160,00", isImported = false, isSelected = true),
        ImportItem("e2", "Dinner", "€ 32,50", isImported = false, isSelected = false),
        ImportItem("e3", "Museum", "€ 12,00", isImported = true, isSelected = true),
        ImportItem("e4", "Taxi", "€ 9,00", isImported = false, isSelected = false, isPaymentImported = true),
    ),
    categories = listOf(
        CategoryOption(1, CategoryLabel("groceries", "Groceries", 0)),
        CategoryOption(2, CategoryLabel("dining", "Dining out", 1)),
        CategoryOption(8, CategoryLabel("other", "Other", 7)),
    ),
    selectedCategoryId = 8,
)

@Preview
@Composable
private fun ImportFromSplitDarkPreview() {
    PlazaTheme(darkTheme = true) { ImportFromSplitScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ImportFromSplitLightPreview() {
    PlazaTheme(darkTheme = false) {
        ImportFromSplitScreen(state = previewState.copy(budgetCurrencyCode = "EUR"), onIntent = {})
    }
}
