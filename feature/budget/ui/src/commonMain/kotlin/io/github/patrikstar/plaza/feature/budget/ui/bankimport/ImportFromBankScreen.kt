package io.github.patrikstar.plaza.feature.budget.ui.bankimport

import androidx.compose.foundation.layout.Column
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
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankEffect
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankIntent
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankUiState
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportFromBankViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.bankimport.ImportPaymentItem
import io.github.patrikstar.plaza.feature.budget.ui.displayName
import io.github.patrikstar.plaza.feature.budget.ui.month.ColorDot
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_conversion_note
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_item_subtitle
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_nothing_body
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_nothing_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_payments
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_share_imported
import io.github.patrikstar.plaza.feature.budget.ui.resources.bank_import_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.ic_budget
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_already_imported
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_button
import io.github.patrikstar.plaza.feature.budget.ui.resources.import_done
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Card payments to move into the budget (ADR-029); each goes to the category of what it bought. */
@Composable
public fun ImportFromBankRoute(
    modifier: Modifier = Modifier,
    viewModel: ImportFromBankViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is ImportFromBankEffect.Imported ->
                snackbarHostState.showSnackbar(getPluralString(Res.plurals.import_done, effect.count, effect.count))
        }
    }
    ImportFromBankScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ImportFromBankScreen(
    state: ImportFromBankUiState,
    onIntent: (ImportFromBankIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.bank_import_title),
        modifier = modifier,
        onBack = { onIntent(ImportFromBankIntent.BackClicked) },
        snackbarHostState = snackbarHostState,
        actionBar = if (state.canImport) {
            {
                PlazaButton(
                    text = pluralStringResource(Res.plurals.import_button, state.selectedCount, state.selectedCount),
                    onClick = { onIntent(ImportFromBankIntent.ImportClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.bank_import_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.hasNothingToImport -> StateMessage(
                title = stringResource(Res.string.bank_import_nothing_title),
                body = stringResource(Res.string.bank_import_nothing_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_budget),
            )
            else -> ImportContent(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun ImportContent(
    state: ImportFromBankUiState,
    onIntent: (ImportFromBankIntent) -> Unit,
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
                    text = stringResource(Res.string.bank_import_conversion_note, state.budgetCurrencyCode),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.statusWarning,
                    modifier = Modifier.padding(vertical = PlazaSpacing.xs),
                )
            }
        }
        sectionHeader(key = "payments-header") { stringResource(Res.string.bank_import_payments) }
        items(state.items, key = { it.paymentId }) { item ->
            PaymentRow(item, onToggle = { onIntent(ImportFromBankIntent.ItemToggled(item.paymentId)) })
        }
    }
}

/** The whole row toggles, like the Split import; an imported payment stays checked and disabled. */
@Composable
private fun PaymentRow(item: ImportPaymentItem, onToggle: () -> Unit) {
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
        ColorDot(item.category)
        Spacer(Modifier.width(PlazaSpacing.xs))
        Column(Modifier.weight(1f)) {
            Text(item.merchant, style = PlazaTheme.typography.body)
            Text(
                text = when {
                    item.isImported -> stringResource(Res.string.import_already_imported)
                    item.isShareImported -> stringResource(Res.string.bank_import_share_imported)
                    else -> stringResource(
                        Res.string.bank_import_item_subtitle,
                        item.category.displayName(),
                        item.cardLast4,
                        item.day,
                        PlazaStrings.monthInDate(item.month),
                    )
                },
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
        Text(item.amount, style = PlazaTheme.typography.amountRow)
    }
}

private val groceries = CategoryLabel("groceries", "Groceries", 0)
private val dining = CategoryLabel("dining", "Dining out", 1)

private val previewState = ImportFromBankUiState(
    isLoading = false,
    budgetCurrencyCode = "UAH",
    needsConversion = true,
    items = listOf(
        ImportPaymentItem("p1", "Green Basket", "₴ 845,20", "4821", 20, 12, groceries, false, isSelected = true),
        ImportPaymentItem("p2", "Corner Bistro", "€ 32,50", "1937", 19, 12, dining, false, isSelected = false),
        ImportPaymentItem("p3", "Bean & Leaf Café", "₴ 140,00", "4821", 18, 12, dining, true, isSelected = true),
        ImportPaymentItem("p4", "City Taxi", "₴ 220,00", "4821", 17, 12, dining, false, false, isShareImported = true),
    ),
)

@Preview
@Composable
private fun ImportFromBankDarkPreview() {
    PlazaTheme(darkTheme = true) { ImportFromBankScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ImportFromBankNothingLightPreview() {
    PlazaTheme(darkTheme = false) {
        ImportFromBankScreen(
            state = previewState.copy(
                items = previewState.items.map {
                    it.copy(isImported = true)
                },
            ),
            onIntent = {},
        )
    }
}
