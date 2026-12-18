package io.github.patrikstar.plaza.feature.split.ui.addmember

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import io.github.patrikstar.plaza.feature.split.presentation.NameError
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberIntent
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberUiState
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.ui.nameErrorText
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.add_member_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.add_member_name_label
import io.github.patrikstar.plaza.feature.split.ui.resources.add_member_save
import io.github.patrikstar.plaza.feature.split.ui.resources.add_member_title
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_cancel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018): no scaffold. */
@Composable
public fun AddMemberRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: AddMemberViewModel = koinViewModel { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    AddMemberScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun AddMemberScreen(
    state: AddMemberUiState,
    onIntent: (AddMemberIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.add_member_title),
            cancelText = stringResource(Res.string.expense_form_cancel),
            onCancel = { onIntent(AddMemberIntent.CloseClicked) },
            confirmText = stringResource(Res.string.add_member_save),
            onConfirm = { onIntent(AddMemberIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 160.dp)) {
                LoadingPlaceholder(stringResource(Res.string.add_member_loading), PaddingValues(PlazaSpacing.md)) {
                    SkeletonCard(SkeletonRowLines)
                }
            }
        } else {
            NameField(state, onIntent)
        }
    }
}

/** Local text state: see the expense form for why the field doesn't show `state.name`. */
@Composable
private fun NameField(state: AddMemberUiState, onIntent: (AddMemberIntent) -> Unit) {
    var name by rememberSaveable { mutableStateOf(state.name) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    PlazaTextField(
        value = name,
        onValueChange = {
            name = it
            onIntent(AddMemberIntent.NameChanged(it))
        },
        label = stringResource(Res.string.add_member_name_label),
        modifier = Modifier
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg)
            .focusRequester(focus),
        errorText = state.nameError?.let { nameErrorText(it, state.nameMaxLength) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onIntent(AddMemberIntent.SaveClicked) }),
    )
}

@Preview
@Composable
private fun AddMemberPreview() {
    PlazaTheme(darkTheme = true) {
        AddMemberScreen(AddMemberUiState(isLoading = false, name = "Bohdan", canSave = true), onIntent = {})
    }
}

@Preview
@Composable
private fun AddMemberErrorPreview() {
    PlazaTheme(darkTheme = false) {
        AddMemberScreen(
            AddMemberUiState(isLoading = false, name = "Anna", nameError = NameError.Duplicate),
            onIntent = {},
        )
    }
}
