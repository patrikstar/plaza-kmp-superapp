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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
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
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.BankPaymentUi
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormDialog
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormIntent
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormUiState
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ParticipantItem
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ParticipantsError
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.PaymentConversion
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.SplitMode
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.SplitRemainder
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.SplitValueError
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.TitleError
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_amount_label
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_bank_payment
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_bank_payment_converted
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_bank_payment_no_rate
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_body
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_confirm
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_delete_title
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_no_participants
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_title_required
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_error_title_too_long
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_paid_by
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_save
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_between
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_equal
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_error_invalid
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_error_range
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_error_required
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_exact
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_left
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_left_percent
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_over
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_over_percent
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_percent
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_shares
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_value_amount
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_value_percent
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_split_value_shares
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
    // A form filled in from the bank only needs a look: the keyboard would cover who shares it.
    LaunchedEffect(Unit) { if (state.bankPayment == null) titleFocus.requestFocus() }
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
            errorText = state.amountError?.let { PlazaStrings.amountInputError(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        state.bankPayment?.let { PlazaCaption(bankPaymentText(it, state.currencyCode)) }

        SectionHeader(stringResource(Res.string.expense_form_paid_by))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            state.members.forEach { member ->
                PlazaFilterChip(
                    selected = member.id == state.payerId,
                    onClick = { onIntent(ExpenseFormIntent.PayerSelected(member.id)) },
                    label = { Text(member.displayName(you)) },
                )
            }
        }

        SectionHeader(stringResource(Res.string.expense_form_split_between))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            SplitMode.entries.forEach { mode ->
                PlazaFilterChip(
                    selected = mode == state.splitMode,
                    onClick = { onIntent(ExpenseFormIntent.SplitModeSelected(mode)) },
                    label = { Text(splitModeLabel(mode)) },
                )
            }
        }
        Column {
            state.members.forEach { member ->
                ParticipantRow(
                    member = member,
                    name = member.displayName(you),
                    onToggle = { onIntent(ExpenseFormIntent.ParticipantToggled(member.id)) },
                )
                if (member.isParticipant && state.splitMode != SplitMode.Equal) {
                    // Keyed by mode: switching modes refills every value from the ViewModel.
                    key(member.id, state.splitMode) {
                        SplitValueField(
                            member = member,
                            mode = state.splitMode,
                            currencyCode = state.currencyCode,
                            onValueChange = { onIntent(ExpenseFormIntent.SplitValueChanged(member.id, it)) },
                        )
                    }
                }
            }
        }
        state.splitRemainder?.let { remainder -> SplitRemainderText(remainder) }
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

@Composable
private fun SplitValueField(
    member: ParticipantItem,
    mode: SplitMode,
    currencyCode: String,
    onValueChange: (String) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(member.value) }
    PlazaTextField(
        value = value,
        onValueChange = {
            value = it
            onValueChange(it)
        },
        label = splitValueLabel(mode),
        modifier = Modifier.padding(start = SplitValueIndent, bottom = PlazaSpacing.xs),
        errorText = member.valueError?.let { splitValueErrorText(it) },
        suffix = when (mode) {
            SplitMode.Exact -> currencyCode
            SplitMode.Percent -> "%"
            SplitMode.Equal, SplitMode.Shares -> null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (mode == SplitMode.Shares) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
    )
}

/** Lines the field up with the name, after the avatar. */
private val SplitValueIndent = 48.dp

@Composable
private fun SplitRemainderText(remainder: SplitRemainder) {
    val text = when (remainder) {
        is SplitRemainder.Amount -> stringResource(
            if (remainder.isOver) Res.string.expense_form_split_over else Res.string.expense_form_split_left,
            remainder.amount,
        )
        is SplitRemainder.Percent -> stringResource(
            if (remainder.isOver) {
                Res.string.expense_form_split_over_percent
            } else {
                Res.string.expense_form_split_left_percent
            },
            remainder.percent,
        )
    }
    Text(
        text = text,
        style = PlazaTheme.typography.caption,
        color = if (remainder.isOver) PlazaTheme.colors.amountNegative else PlazaTheme.colors.statusWarning,
    )
}

@Composable
private fun bankPaymentText(payment: BankPaymentUi, groupCurrencyCode: String): String = when (payment.conversion) {
    PaymentConversion.NotNeeded -> stringResource(Res.string.expense_form_bank_payment, payment.amount)
    PaymentConversion.TodaysRate -> stringResource(Res.string.expense_form_bank_payment_converted, payment.amount)
    PaymentConversion.NoRate ->
        stringResource(Res.string.expense_form_bank_payment_no_rate, payment.amount, groupCurrencyCode)
}

@Composable
private fun splitModeLabel(mode: SplitMode): String = stringResource(
    when (mode) {
        SplitMode.Equal -> Res.string.expense_form_split_equal
        SplitMode.Exact -> Res.string.expense_form_split_exact
        SplitMode.Shares -> Res.string.expense_form_split_shares
        SplitMode.Percent -> Res.string.expense_form_split_percent
    },
)

@Composable
private fun splitValueLabel(mode: SplitMode): String = stringResource(
    when (mode) {
        SplitMode.Shares -> Res.string.expense_form_split_value_shares
        SplitMode.Percent -> Res.string.expense_form_split_value_percent
        SplitMode.Equal, SplitMode.Exact -> Res.string.expense_form_split_value_amount
    },
)

@Composable
private fun splitValueErrorText(error: SplitValueError): String = stringResource(
    when (error) {
        SplitValueError.Required -> Res.string.expense_form_split_error_required
        SplitValueError.InvalidFormat -> Res.string.expense_form_split_error_invalid
        SplitValueError.OutOfRange -> Res.string.expense_form_split_error_range
    },
)

/**
 * The whole row toggles (big touch target, one TalkBack element "Olena, checkbox, checked"); the share the
 * participant ends up with is shown at the end.
 */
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
        member.share?.takeIf { member.isParticipant }?.let { share ->
            Text(share, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            Spacer(Modifier.width(PlazaSpacing.xs))
        }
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

private val previewSharesState = ExpenseFormUiState(
    isLoading = false,
    title = "Wine tasting",
    amount = "900",
    currencyCode = "UAH",
    members = listOf(
        ParticipantItem("me", "Dmytro", isMe = true, isParticipant = true, value = "1", share = "₴ 300,00"),
        ParticipantItem("olena", "Olena", isMe = false, isParticipant = true, value = "2", share = "₴ 600,00"),
        ParticipantItem("taras", "Taras", isMe = false, isParticipant = false),
    ),
    payerId = "olena",
    splitMode = SplitMode.Shares,
    canSave = true,
)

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
private fun ExpenseFormSharesPreview() {
    PreviewScreen(previewSharesState, dark = true)
}

@Preview
@Composable
private fun ExpenseFormExactRemainderPreview() {
    PreviewScreen(
        previewSharesState.copy(
            splitMode = SplitMode.Exact,
            members = previewSharesState.members.map { it.copy(value = "300", share = null) },
            splitRemainder = SplitRemainder.Amount("₴ 300,00", isOver = false),
            canSave = false,
        ),
        dark = false,
    )
}

@Preview
@Composable
private fun ExpenseFormFromBankPreview() {
    PreviewScreen(
        previewState.copy(bankPayment = BankPaymentUi("€ 6,10", PaymentConversion.TodaysRate)),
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
