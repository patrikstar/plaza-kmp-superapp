package io.github.patrikstar.plaza.feature.split.ui.creategroup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.NameError
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupIntent
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupUiState
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.nameErrorText
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_add_member
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_currency
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_member_label
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_members
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_members_hint
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_name_label
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_remove_member
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_save
import io.github.patrikstar.plaza.feature.split.ui.resources.create_group_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018): no scaffold. */
@Composable
public fun CreateGroupRoute(
    route: SplitRoute.CreateGroup,
    modifier: Modifier = Modifier,
    viewModel: CreateGroupViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CreateGroupScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateGroupScreen(
    state: CreateGroupUiState,
    onIntent: (CreateGroupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local text state: see the expense form for why fields don't show the state's text.
    var name by rememberSaveable { mutableStateOf(state.name) }
    val nameFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { nameFocus.requestFocus() }
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.create_group_title),
            onCancel = { onIntent(CreateGroupIntent.CloseClicked) },
            confirmText = stringResource(Res.string.create_group_save),
            onConfirm = { onIntent(CreateGroupIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PlazaSpacing.md)
                .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            PlazaTextField(
                value = name,
                onValueChange = {
                    name = it
                    onIntent(CreateGroupIntent.NameChanged(it))
                },
                label = stringResource(Res.string.create_group_name_label),
                modifier = Modifier.focusRequester(nameFocus),
                errorText = state.nameError?.let { nameErrorText(it, state.nameMaxLength) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )

            SectionHeader(stringResource(Res.string.create_group_currency))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                state.currencyCodes.forEach { code ->
                    PlazaFilterChip(
                        selected = code == state.selectedCurrencyCode,
                        onClick = { onIntent(CreateGroupIntent.CurrencySelected(code)) },
                        label = { Text(code) },
                    )
                }
            }

            SectionHeader(stringResource(Res.string.create_group_members))
            Text(
                text = stringResource(Res.string.create_group_members_hint),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
            state.memberNames.forEachIndexed { index, member ->
                MemberRow(member, onRemove = { onIntent(CreateGroupIntent.MemberRemoved(index)) })
            }
            NewMemberField(state, onIntent)
        }
    }
}

@Composable
private fun MemberRow(name: String, onRemove: () -> Unit) {
    val removeLabel = stringResource(Res.string.create_group_remove_member, name)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        InitialAvatar(name)
        Spacer(Modifier.width(PlazaSpacing.sm))
        Text(name, style = PlazaTheme.typography.body, modifier = Modifier.weight(1f))
        TextButton(onClick = onRemove, modifier = Modifier.semantics { contentDescription = removeLabel }) {
            Text("✕", color = PlazaTheme.colors.textSecondary)
        }
    }
}

/** The field clears only when the name was accepted, so a rejected name stays for editing. */
@Composable
private fun NewMemberField(state: CreateGroupUiState, onIntent: (CreateGroupIntent) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    var submitted by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.memberNames, state.memberNameError) {
        if (submitted != null && state.memberNameError == null) draft = ""
        submitted = null
    }
    val add = {
        submitted = draft
        onIntent(CreateGroupIntent.MemberAdded(draft))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PlazaTextField(
            value = draft,
            onValueChange = { draft = it },
            label = stringResource(Res.string.create_group_member_label),
            modifier = Modifier.weight(1f),
            errorText = state.memberNameError?.let { nameErrorText(it, state.nameMaxLength) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { add() }),
        )
        TextButton(onClick = add, enabled = draft.isNotBlank()) {
            Text(stringResource(Res.string.create_group_add_member), style = PlazaTheme.typography.label)
        }
    }
}

private val previewState = CreateGroupUiState(
    name = "Hiking in the Carpathians",
    currencyCodes = listOf("UAH", "EUR", "USD"),
    selectedCurrencyCode = "UAH",
    memberNames = listOf("Olena", "Taras"),
    canSave = true,
)

@Preview
@Composable
private fun CreateGroupPreview() {
    PlazaTheme(darkTheme = true) { CreateGroupScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CreateGroupErrorsPreview() {
    PlazaTheme(darkTheme = false) {
        CreateGroupScreen(
            previewState.copy(name = "", nameError = NameError.Required, memberNameError = NameError.Duplicate),
            onIntent = {},
        )
    }
}
