package io.github.patrikstar.plaza.feature.split.ui.expenseform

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
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormDialog
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormIntent
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormUiState
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ParticipantItem
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ParticipantsError
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.TitleError
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_amount_label
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_cancel
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_body
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_confirm
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_title
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_amount_fraction
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_amount_invalid
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_amount_not_positive
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_amount_required
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_amount_too_large
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_no_participants
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_title_required
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_title_too_long
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_paid_by
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_save
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_between
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_title
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_title_edit
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_title_label
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_you
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun ExpenseFormRoute(
    route: SplitRoute.ExpenseForm,
    modifier: Modifier = Modifier,
    viewModel: ExpenseFormViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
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
                ExpenseFormDialog.ConfirmDelete -> ConfirmDialog(
                    title = stringResource(Res.string.expense_form_delete_title),
                    body = stringResource(Res.string.expense_form_delete_body),
                    confirmText = stringResource(Res.string.expense_form_delete_confirm),
                    onConfirm = { viewModel.onIntent(ExpenseFormIntent.DeleteConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun ExpenseFormScreen(
    state: ExpenseFormUiState,
    onIntent: (ExpenseFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        // Save lives in the header, like the SwiftUI sheet's confirmation item: always visible, also above the keyboard.
        PlazaSheetHeader(
            title = stringResource(
                if (state.isEditing) Res.string.expense_form_title_edit else Res.string.expense_form_title,
            ),
            cancelText = stringResource(Res.string.expense_form_cancel),
            onCancel = { onIntent(ExpenseFormIntent.CloseClicked) },
            confirmText = stringResource(Res.string.expense_form_save),
            onConfirm = { onIntent(ExpenseFormIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
        when {
            state.isLoading -> Box(Modifier.heightIn(min = 320.dp)) {
                LoadingPlaceholder(stringResource(Res.string.expense_form_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
            else -> Form(state, onIntent)
        }
    }
}

/**
 * The text fields keep their text in local state instead of showing `state.title`: the state arrives a frame later,
 * and a text field whose value lags behind the keyboard drops characters.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(state: ExpenseFormUiState, onIntent: (ExpenseFormIntent) -> Unit) {
    val you = stringResource(Res.string.expense_form_you)
    var title by rememberSaveable { mutableStateOf(state.title) }
    var amount by rememberSaveable { mutableStateOf(state.amount) }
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
                onIntent(ExpenseFormIntent.TitleChanged(it))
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
                onIntent(ExpenseFormIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.expense_form_amount_label),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )

        SectionHeader(stringResource(Res.string.expense_form_paid_by))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            state.members.forEach { member ->
                FilterChip(
                    selected = member.id == state.payerId,
                    onClick = { onIntent(ExpenseFormIntent.PayerSelected(member.id)) },
                    label = { Text(member.displayName(you)) },
                )
            }
        }

        SectionHeader(stringResource(Res.string.expense_form_split_between))
        Column {
            state.members.forEach { member ->
                ParticipantRow(
                    member = member,
                    name = member.displayName(you),
                    onToggle = { onIntent(ExpenseFormIntent.ParticipantToggled(member.id)) },
                )
            }
        }
        if (state.participantsError == ParticipantsError.NoneSelected) {
            Text(
                text = stringResource(Res.string.expense_form_error_no_participants),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.amountNegative,
            )
        }
        if (state.isEditing) {
            TextButton(
                onClick = { onIntent(ExpenseFormIntent.DeleteClicked) },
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
    TitleError.Required -> stringResource(Res.string.expense_form_error_title_required)
    TitleError.TooLong -> stringResource(Res.string.expense_form_error_title_too_long, maxLength)
}

@Composable
private fun amountErrorText(error: AmountInputError): String = when (error) {
    AmountInputError.Required -> stringResource(Res.string.expense_form_error_amount_required)
    AmountInputError.InvalidFormat -> stringResource(Res.string.expense_form_error_amount_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.expense_form_error_amount_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.expense_form_error_amount_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.expense_form_error_amount_too_large)
}

private val previewState = ExpenseFormUiState(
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
private fun PreviewScreen(state: ExpenseFormUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) {
        ExpenseFormScreen(state = state, onIntent = {})
    }
}

@Preview
@Composable
private fun ExpenseFormDarkPreview() {
    PreviewScreen(previewState, dark = true)
}

@Preview
@Composable
private fun ExpenseFormLightPreview() {
    PreviewScreen(previewState, dark = false)
}

@Preview
@Composable
private fun ExpenseFormErrorsPreview() {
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
private fun ExpenseFormEditPreview() {
    PreviewScreen(previewState.copy(isEditing = true), dark = false)
}

@Preview
@Composable
private fun ExpenseFormLoadingPreview() {
    PreviewScreen(ExpenseFormUiState(isLoading = true), dark = true)
}
