package io.github.patrikstar.plaza.feature.split.ui.addexpense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.AddExpenseIntent
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.AddExpenseUiState
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.AddExpenseViewModel
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.ParticipantItem
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.ParticipantsError
import io.github.patrikstar.plaza.feature.split.presentation.addexpense.TitleError
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_amount_label
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_cancel
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_amount_fraction
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_amount_invalid
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_amount_not_positive
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_amount_required
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_amount_too_large
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_no_participants
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_title_required
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_error_title_too_long
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_paid_by
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_save
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_split_between
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_title
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_title_label
import io.github.patrikstar.plaza.feature.split.ui.resources.add_expense_you
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_not_found_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_not_found_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Stateful entry: ViewModel from Koin (scoped to this back stack entry), state and overlays.
 * Rendered inside the shell's bottom sheet (`SplitRoute.AddExpense` is a `ModalRoute`, ADR-018), so it draws only
 * the sheet's content — no scaffold, no app bar.
 */
@Composable
public fun AddExpenseRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: AddExpenseViewModel = koinViewModel { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    // No AddExpenseEffect cases: success closes the sheet through the Navigator, failures are overlay dialogs.
    AddExpenseScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed)
}

/** Stateless rendering: state in, intents out. Previews and UI tests use this directly. */
@Composable
internal fun AddExpenseScreen(
    state: AddExpenseUiState,
    onIntent: (AddExpenseIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        // Save lives in the header, like the SwiftUI sheet's confirmation item: always visible, also above the keyboard.
        PlazaSheetHeader(
            title = stringResource(Res.string.add_expense_title),
            cancelText = stringResource(Res.string.add_expense_cancel),
            onCancel = { onIntent(AddExpenseIntent.CloseClicked) },
            confirmText = stringResource(Res.string.add_expense_save),
            onConfirm = { onIntent(AddExpenseIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
        when {
            state.isLoading -> Box(Modifier.heightIn(min = 320.dp)) {
                LoadingPlaceholder(stringResource(Res.string.add_expense_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
            state.isNotFound -> Box(Modifier.heightIn(min = 240.dp)) {
                StateMessage(
                    title = stringResource(Res.string.group_details_not_found_title),
                    body = stringResource(Res.string.group_details_not_found_body),
                    contentPadding = contentPadding,
                )
            }
            else -> Form(state, onIntent)
        }
    }
}

/**
 * The text fields keep their text in local state and send every change as an intent, instead of showing
 * `state.title`: the Kotlin state arrives one frame later (`collectAsStateWithLifecycle`), and a text field whose
 * value lags behind the keyboard drops characters. Kotlin never rewrites the text, so the two can't disagree.
 * `rememberSaveable`: the typed text also survives configuration changes in the composition, like the ViewModel.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(state: AddExpenseUiState, onIntent: (AddExpenseIntent) -> Unit) {
    val you = stringResource(Res.string.add_expense_you)
    var title by rememberSaveable { mutableStateOf(state.title) }
    var amount by rememberSaveable { mutableStateOf(state.amount) }
    // Like the SwiftUI sheet: the cursor starts in Title, so the keyboard opens with the sheet.
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { titleFocus.requestFocus() }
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
                onIntent(AddExpenseIntent.TitleChanged(it))
            },
            label = stringResource(Res.string.add_expense_title_label),
            modifier = Modifier.focusRequester(titleFocus),
            errorText = state.titleError?.let { titleErrorText(it, state.titleMaxLength) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(AddExpenseIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.add_expense_amount_label),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )

        SectionHeader(stringResource(Res.string.add_expense_paid_by))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            state.members.forEach { member ->
                FilterChip(
                    selected = member.id == state.payerId,
                    onClick = { onIntent(AddExpenseIntent.PayerSelected(member.id)) },
                    label = { Text(member.displayName(you)) },
                )
            }
        }

        SectionHeader(stringResource(Res.string.add_expense_split_between))
        Column {
            state.members.forEach { member ->
                ParticipantRow(
                    member = member,
                    name = member.displayName(you),
                    onToggle = { onIntent(AddExpenseIntent.ParticipantToggled(member.id)) },
                )
            }
        }
        if (state.participantsError == ParticipantsError.NoneSelected) {
            Text(
                text = stringResource(Res.string.add_expense_error_no_participants),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.amountNegative,
            )
        }
    }
}

/** The whole row toggles (big touch target, one TalkBack element "Olena, checkbox, checked"). */
@Composable
private fun ParticipantRow(member: ParticipantItem, name: String, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = member.isParticipant, role = Role.Checkbox, onValueChange = { onToggle() }),
    ) {
        InitialAvatar(name)
        Spacer(Modifier.width(PlazaSpacing.sm))
        Text(name, style = PlazaTheme.typography.body, modifier = Modifier.weight(1f))
        // onCheckedChange = null: the row handles the click, the checkbox only shows the value.
        Checkbox(checked = member.isParticipant, onCheckedChange = null)
    }
}

private fun ParticipantItem.displayName(you: String): String = if (isMe) you else name

@Composable
private fun titleErrorText(error: TitleError, maxLength: Int): String = when (error) {
    TitleError.Required -> stringResource(Res.string.add_expense_error_title_required)
    TitleError.TooLong -> stringResource(Res.string.add_expense_error_title_too_long, maxLength)
}

@Composable
private fun amountErrorText(error: AmountInputError): String = when (error) {
    AmountInputError.Required -> stringResource(Res.string.add_expense_error_amount_required)
    AmountInputError.InvalidFormat -> stringResource(Res.string.add_expense_error_amount_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.add_expense_error_amount_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.add_expense_error_amount_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.add_expense_error_amount_too_large)
}

// --- Previews (stateless screen with hand-made state; no Koin, no ViewModel) ---

private val previewState = AddExpenseUiState(
    isLoading = false,
    title = "Taxi",
    amount = "300",
    currencyCode = "UAH",
    members = listOf(
        ParticipantItem("me", "Dmytro", isMe = true, isParticipant = true),
        ParticipantItem("andrii", "Andrii", isMe = false, isParticipant = true),
        ParticipantItem("olena", "Olena", isMe = false, isParticipant = false),
        ParticipantItem("taras", "Taras", isMe = false, isParticipant = true),
    ),
    payerId = "me",
    canSave = true,
)

@Composable
private fun PreviewScreen(state: AddExpenseUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) {
        AddExpenseScreen(state = state, onIntent = {})
    }
}

@Preview
@Composable
private fun AddExpenseDarkPreview() {
    PreviewScreen(previewState, dark = true)
}

@Preview
@Composable
private fun AddExpenseLightPreview() {
    PreviewScreen(previewState, dark = false)
}

@Preview
@Composable
private fun AddExpenseErrorsPreview() {
    PreviewScreen(
        previewState.copy(
            title = "",
            titleError = TitleError.Required,
            amount = "12,345",
            amountError = AmountInputError.TooManyFractionDigits,
            members = previewState.members.map { it.copy(isParticipant = false) },
            participantsError = ParticipantsError.NoneSelected,
            canSave = false,
        ),
        dark = true,
    )
}

@Preview
@Composable
private fun AddExpenseLoadingPreview() {
    PreviewScreen(AddExpenseUiState(isLoading = true), dark = true)
}
