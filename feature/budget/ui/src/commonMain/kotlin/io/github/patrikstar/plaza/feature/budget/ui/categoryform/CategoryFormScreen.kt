package io.github.patrikstar.plaza.feature.budget.ui.categoryform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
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
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.categoryform.CategoryFormIntent
import io.github.patrikstar.plaza.feature.budget.presentation.categoryform.CategoryFormUiState
import io.github.patrikstar.plaza.feature.budget.presentation.categoryform.CategoryFormViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.budget.ui.amountErrorText
import io.github.patrikstar.plaza.feature.budget.ui.displayName
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_limit_hint
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_limit_label
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_name_label
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_preset_note
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_form_title_edit
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_cancel
import io.github.patrikstar.plaza.feature.budget.ui.resources.expense_form_save
import io.github.patrikstar.plaza.feature.budget.ui.titleErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun CategoryFormRoute(
    route: BudgetRoute.CategoryForm,
    modifier: Modifier = Modifier,
    viewModel: CategoryFormViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CategoryFormScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun CategoryFormScreen(
    state: CategoryFormUiState,
    onIntent: (CategoryFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(
                if (state.isEditing) Res.string.category_form_title_edit else Res.string.category_form_title,
            ),
            cancelText = stringResource(Res.string.expense_form_cancel),
            onCancel = { onIntent(CategoryFormIntent.CloseClicked) },
            confirmText = stringResource(Res.string.expense_form_save),
            onConfirm = { onIntent(CategoryFormIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 200.dp)) {
                val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
                LoadingPlaceholder(stringResource(Res.string.category_form_loading), contentPadding) {
                    repeat(2) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            Form(state, onIntent)
        }
    }
}

@Composable
private fun Form(state: CategoryFormUiState, onIntent: (CategoryFormIntent) -> Unit) {
    var name by rememberSaveable { mutableStateOf(state.name) }
    var limit by rememberSaveable { mutableStateOf(state.limit) }
    val firstField = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!state.isEditing) firstField.requestFocus() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        if (state.canRename) {
            PlazaTextField(
                value = name,
                onValueChange = {
                    name = it
                    onIntent(CategoryFormIntent.NameChanged(it))
                },
                label = stringResource(Res.string.category_form_name_label),
                modifier = Modifier.focusRequester(firstField),
                errorText = state.nameError?.let { titleErrorText(it, state.nameMaxLength) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )
        } else {
            Text(
                text = CategoryLabel(state.presetKey, state.name, colorIndex = 0).displayName(),
                style = PlazaTheme.typography.title,
            )
            Text(
                text = stringResource(Res.string.category_form_preset_note),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
        PlazaTextField(
            value = limit,
            onValueChange = {
                limit = it
                onIntent(CategoryFormIntent.LimitChanged(it))
            },
            label = stringResource(Res.string.category_form_limit_label),
            suffix = state.currencyCode,
            errorText = state.limitError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        Text(
            text = stringResource(Res.string.category_form_limit_hint),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

@Preview
@Composable
private fun CategoryFormNewPreview() {
    PlazaTheme(darkTheme = true) {
        CategoryFormScreen(
            state = CategoryFormUiState(isLoading = false, name = "Pets", currencyCode = "UAH", canSave = true),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun CategoryFormPresetPreview() {
    PlazaTheme(darkTheme = false) {
        CategoryFormScreen(
            state = CategoryFormUiState(
                isLoading = false,
                isEditing = true,
                presetKey = "groceries",
                name = "Groceries",
                limit = "6000",
                currencyCode = "UAH",
                canSave = true,
            ),
            onIntent = {},
        )
    }
}
