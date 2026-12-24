package io.github.patrikstar.plaza.feature.budget.ui.expenseform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.presentation.BudgetTitleError
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormDialog
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormIntent
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormUiState
import io.github.patrikstar.plaza.feature.budget.presentation.expenseform.BudgetExpenseFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.ui.categoryChips
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_amount_label
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_category
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_date
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_delete
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_delete_body
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_delete_confirm
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_delete_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_save
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_title_edit
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_title_label
import io.github.patrikstar.plaza.feature.budget.ui.titleErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun ExpenseFormRoute(
    route: BudgetRoute.ExpenseForm,
    modifier: Modifier = Modifier,
    viewModel: BudgetExpenseFormViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ExpenseFormScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                BudgetExpenseFormDialog.ConfirmDelete -> ConfirmDialog(
                    title = stringResource(Res.string.expense_form_delete_title),
                    body = stringResource(Res.string.expense_form_delete_body),
                    confirmText = stringResource(Res.string.expense_form_delete_confirm),
                    onConfirm = { viewModel.onIntent(BudgetExpenseFormIntent.DeleteConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun ExpenseFormScreen(
    state: BudgetExpenseFormUiState,
    onIntent: (BudgetExpenseFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(
                if (state.isEditing) Res.string.expense_form_title_edit else Res.string.expense_form_title,
            ),
            onCancel = { onIntent(BudgetExpenseFormIntent.CloseClicked) },
            confirmText = stringResource(Res.string.expense_form_save),
            onConfirm = { onIntent(BudgetExpenseFormIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 320.dp)) {
                val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
                LoadingPlaceholder(stringResource(Res.string.expense_form_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            Form(state, onIntent)
        }
    }
}

/** Local text state, as in Split's expense form: a field whose value lags behind the keyboard drops characters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(state: BudgetExpenseFormUiState, onIntent: (BudgetExpenseFormIntent) -> Unit) {
    var title by rememberSaveable { mutableStateOf(state.title) }
    var amount by rememberSaveable { mutableStateOf(state.amount) }
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!state.isEditing) titleFocus.requestFocus() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        PlazaTextField(
            value = title,
            onValueChange = {
                title = it
                onIntent(BudgetExpenseFormIntent.TitleChanged(it))
            },
            label = stringResource(Res.string.expense_form_title_label),
            modifier = Modifier.focusRequester(titleFocus),
            errorText = state.titleError?.let { titleErrorText(it, state.titleMaxLength) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(BudgetExpenseFormIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.expense_form_amount_label),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { PlazaStrings.amountInputError(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        Text(
            text = stringResource(
                Res.string.expense_form_date,
                state.day,
                PlazaStrings.monthInDate(state.month),
                state.year,
            ),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )

        SectionHeader(stringResource(Res.string.expense_form_category))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            categoryChips(state.categories, state.selectedCategoryId) {
                onIntent(BudgetExpenseFormIntent.CategorySelected(it))
            }
        }

        if (state.isEditing) {
            TextButton(
                onClick = { onIntent(BudgetExpenseFormIntent.DeleteClicked) },
                modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.md),
            ) {
                Text(
                    stringResource(Res.string.expense_form_delete),
                    style = PlazaTheme.typography.label,
                    color = PlazaTheme.colors.amountNegative,
                )
            }
        }
    }
}

private val previewState = BudgetExpenseFormUiState(
    isLoading = false,
    title = "Silpo",
    amount = "1240",
    currencyCode = "UAH",
    categories = listOf(
        CategoryOption(1, CategoryLabel("groceries", "Groceries", 0)),
        CategoryOption(2, CategoryLabel("dining", "Dining out", 1)),
        CategoryOption(3, CategoryLabel(null, "Pets", 2)),
    ),
    selectedCategoryId = 1,
    year = 2026,
    month = 12,
    day = 19,
    canSave = true,
)

@Preview
@Composable
private fun ExpenseFormDarkPreview() {
    PlazaTheme(darkTheme = true) { ExpenseFormScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ExpenseFormEditLightPreview() {
    PlazaTheme(darkTheme = false) { ExpenseFormScreen(state = previewState.copy(isEditing = true), onIntent = {}) }
}

@Preview
@Composable
private fun ExpenseFormErrorsPreview() {
    PlazaTheme(darkTheme = true) {
        ExpenseFormScreen(
            state = previewState.copy(
                title = "",
                titleError = BudgetTitleError.Required,
                amount = "12,345",
                amountError = AmountInputError.TooManyFractionDigits,
                canSave = false,
            ),
            onIntent = {},
        )
    }
}
