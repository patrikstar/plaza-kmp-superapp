package io.github.patrikstar.plaza.feature.banking.ui.send

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCodeField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.send.AccountInputError
import io.github.patrikstar.plaza.feature.banking.presentation.send.PaymentCodeError
import io.github.patrikstar.plaza.feature.banking.presentation.send.PaymentReview
import io.github.patrikstar.plaza.feature.banking.presentation.send.PersonOption
import io.github.patrikstar.plaza.feature.banking.presentation.send.RecipientOption
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendError
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendMoneyIntent
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendMoneyUiState
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendMoneyViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.send.SendStep
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.banking.ui.AccountChips
import io.github.patrikstar.plaza.feature.banking.ui.ChipRow
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_account_error_currency
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_account_error_invalid
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_account_error_required
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_amount
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_amount_fixed
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_emailed
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_expired
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_invalid
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_label
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_note
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_code_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_continue
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_error_insufficient
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_error_no_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_error_recipient_currency
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_error_recipient_not_found
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_error_same_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_from
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_get_code
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_name
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_name_error
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_new_code
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_new_recipient
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_people
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_purpose
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_recipients
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_amount
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_from
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_purpose
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_review_to
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_save_recipient
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_send
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_simulated
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.send_to
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun SendMoneyRoute(
    route: BankingRoute.SendMoney,
    modifier: Modifier = Modifier,
    viewModel: SendMoneyViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SendMoneyScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

/** System back walks the steps back like the app bar's arrow; from the form it leaves the screen. */
@Composable
internal fun SendMoneyScreen(
    state: SendMoneyUiState,
    onIntent: (SendMoneyIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.step != SendStep.Form,
        onBackCompleted = { onIntent(SendMoneyIntent.BackClicked) },
    )
    PlazaScreenScaffold(
        title = stringResource(
            when (state.step) {
                SendStep.Form -> Res.string.send_title
                SendStep.Review -> Res.string.send_review_title
                SendStep.Code -> Res.string.send_code_title
            },
        ),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(SendMoneyIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.send_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(bottom = PlazaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                when (state.step) {
                    SendStep.Form -> Form(state, onIntent)
                    SendStep.Review -> state.review?.let { Review(it, state.isSending, onIntent) }
                    SendStep.Code -> Code(state, onIntent)
                }
            }
        }
    }
}

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun Form(state: SendMoneyUiState, onIntent: (SendMoneyIntent) -> Unit) {
    Recipient(state, onIntent)
    SectionHeader(stringResource(Res.string.send_from))
    AccountChips(state.accounts, state.fromId) { onIntent(SendMoneyIntent.FromSelected(it)) }
    if (state.isAmountFixed) {
        PlazaCard(Modifier.fillMaxWidth().padding(top = PlazaSpacing.sm)) {
            ReviewLine(stringResource(Res.string.send_amount_fixed), state.fixedAmount.orEmpty())
        }
    } else {
        var amount by rememberSaveable { mutableStateOf(state.amount) }
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(SendMoneyIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.send_amount),
            modifier = Modifier.padding(top = PlazaSpacing.sm),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { PlazaStrings.amountInputError(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
    }
    state.purpose?.let { Caption(stringResource(Res.string.send_purpose, it)) }
    state.formError?.let { error ->
        Text(
            text = sendErrorText(error, state.currencyCode),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.amountNegative,
        )
    }
    PlazaButton(
        text = stringResource(Res.string.send_continue),
        onClick = { onIntent(SendMoneyIntent.ContinueClicked) },
        modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.sm),
    )
    Caption(stringResource(Res.string.send_simulated))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recipient(state: SendMoneyUiState, onIntent: (SendMoneyIntent) -> Unit) {
    if (state.recipients.isNotEmpty()) {
        SectionHeader(stringResource(Res.string.send_recipients))
        ChipRow {
            state.recipients.forEach { recipient ->
                PlazaFilterChip(
                    selected = recipient.id == state.selectedRecipientId,
                    onClick = { onIntent(SendMoneyIntent.RecipientSelected(recipient.id)) },
                    label = { Text("${recipient.name} · ${recipient.account}") },
                )
            }
            PlazaFilterChip(
                selected = state.isNewRecipient,
                onClick = { onIntent(SendMoneyIntent.NewRecipientClicked) },
                label = { Text(stringResource(Res.string.send_new_recipient)) },
            )
        }
    }
    if (!state.isNewRecipient) return
    SectionHeader(stringResource(Res.string.send_to))
    var name by rememberSaveable { mutableStateOf(state.name) }
    PlazaTextField(
        value = name,
        onValueChange = {
            name = it
            onIntent(SendMoneyIntent.NameChanged(it))
        },
        label = stringResource(Res.string.send_name),
        errorText = if (state.nameError) stringResource(Res.string.send_name_error) else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    if (state.people.isNotEmpty()) {
        Caption(stringResource(Res.string.send_people))
        ChipRow {
            state.people.forEach { person ->
                PlazaFilterChip(
                    selected = person.name == state.name,
                    onClick = {
                        name = person.name
                        onIntent(SendMoneyIntent.PersonSelected(person.name))
                    },
                    label = { Text(person.name) },
                )
            }
        }
    }
    var account by rememberSaveable { mutableStateOf(state.account) }
    PlazaTextField(
        value = account,
        onValueChange = {
            account = it
            onIntent(SendMoneyIntent.AccountChanged(it))
        },
        label = stringResource(Res.string.send_account),
        errorText = state.accountError?.let { accountErrorText(it, state.currencyCode) },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Next,
        ),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = state.saveRecipient,
            onCheckedChange = { onIntent(SendMoneyIntent.SaveRecipientChanged(it)) },
        )
        Text(stringResource(Res.string.send_save_recipient), style = PlazaTheme.typography.body)
    }
}

@Composable
private fun Review(review: PaymentReview, isSending: Boolean, onIntent: (SendMoneyIntent) -> Unit) {
    PlazaCard(Modifier.fillMaxWidth()) {
        ReviewLine(stringResource(Res.string.send_review_to), review.recipientName)
        ReviewLine(stringResource(Res.string.send_review_account), review.recipientAccount)
        ReviewLine(stringResource(Res.string.send_review_from), review.fromAccountName)
        ReviewLine(stringResource(Res.string.send_review_amount), review.amount)
        review.purpose?.let { ReviewLine(stringResource(Res.string.send_review_purpose), it) }
    }
    if (review.needsCode) Caption(stringResource(Res.string.send_code_note))
    PlazaButton(
        text = stringResource(if (review.needsCode) Res.string.send_get_code else Res.string.send_send),
        onClick = { onIntent(SendMoneyIntent.SendClicked) },
        modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.sm),
        enabled = !isSending,
    )
}

@Composable
private fun Code(state: SendMoneyUiState, onIntent: (SendMoneyIntent) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Caption(stringResource(Res.string.send_code_emailed))
    PlazaCodeField(
        value = state.code,
        length = state.codeLength,
        onValueChange = { onIntent(SendMoneyIntent.CodeChanged(it)) },
        accessibilityLabel = stringResource(Res.string.send_code_label),
        modifier = Modifier.focusRequester(focus),
        errorText = state.codeError?.let { codeErrorText(it) },
        enabled = !state.isSending && state.codeError != PaymentCodeError.Expired,
    )
    TextButton(onClick = { onIntent(SendMoneyIntent.NewCodeClicked) }, enabled = !state.isSending) {
        Text(stringResource(Res.string.send_new_code))
    }
}

@Composable
private fun ReviewLine(label: String, value: String) {
    Column(Modifier.padding(vertical = PlazaSpacing.xs)) {
        Text(label, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
        Text(value, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
}

@Composable
private fun accountErrorText(error: AccountInputError, currencyCode: String): String = when (error) {
    AccountInputError.Required -> stringResource(Res.string.send_account_error_required)
    AccountInputError.Invalid -> stringResource(Res.string.send_account_error_invalid)
    AccountInputError.WrongCurrency -> stringResource(Res.string.send_account_error_currency, currencyCode)
}

@Composable
private fun sendErrorText(error: SendError, currencyCode: String): String = when (error) {
    SendError.InsufficientFunds -> stringResource(Res.string.send_error_insufficient)
    SendError.NoAccountInCurrency -> stringResource(Res.string.send_error_no_account, currencyCode)
    SendError.RecipientNotFound -> stringResource(Res.string.send_error_recipient_not_found)
    SendError.RecipientCurrency -> stringResource(Res.string.send_error_recipient_currency, currencyCode)
    SendError.SameAccount -> stringResource(Res.string.send_error_same_account)
}

@Composable
private fun codeErrorText(error: PaymentCodeError): String = stringResource(
    when (error) {
        PaymentCodeError.Invalid -> Res.string.send_code_invalid
        PaymentCodeError.Expired -> Res.string.send_code_expired
    },
)

private val previewState = SendMoneyUiState(
    isLoading = false,
    recipients = listOf(
        RecipientOption("r1", "Olena Kovalenko", "UA32 … 9876", isCard = false),
        RecipientOption("r2", "Andrii Melnyk", "•••• 4321", isCard = true),
    ),
    people = listOf(PersonOption("Iryna", "Weekend in Lviv")),
    name = "Iryna",
    account = "UA21 3220",
    accountError = AccountInputError.Invalid,
    accounts = listOf(AccountOption("a", "Regular account", "₴ 48 210,50", "UAH")),
    fromId = "a",
    amount = "1200",
    currencyCode = "UAH",
)

@Preview
@Composable
private fun SendMoneyFormPreview() {
    PlazaTheme(darkTheme = true) { SendMoneyScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SendMoneyReviewPreview() {
    PlazaTheme(darkTheme = false) {
        SendMoneyScreen(
            state = previewState.copy(
                step = SendStep.Review,
                review = PaymentReview("Olena Kovalenko", "UA32 … 9876", "Regular account", "₴ 12 000,00", null, true),
            ),
            onIntent = {},
        )
    }
}
