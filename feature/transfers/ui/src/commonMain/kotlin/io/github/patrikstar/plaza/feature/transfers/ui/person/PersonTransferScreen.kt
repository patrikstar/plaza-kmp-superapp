package io.github.patrikstar.plaza.feature.transfers.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransfer
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferError
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferIntent
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferUiState
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransferViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.transfers.ui.AccountChips
import io.github.patrikstar.plaza.feature.transfers.ui.PaymentCodeForm
import io.github.patrikstar.plaza.feature.transfers.ui.resources.Res
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_account
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_asked
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_error_currency
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_error_no_account
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_error_not_for_sale
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_error_offline
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_error_request_closed
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_held_note
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_note
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_pay
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_request
import io.github.patrikstar.plaza.feature.transfers.ui.resources.person_title
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_amount
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_code_title
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_error_insufficient
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_error_no_account
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_loading
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_send
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun PersonTransferRoute(
    target: PersonTransfer,
    modifier: Modifier = Modifier,
    viewModel: PersonTransferViewModel = koinViewModel(key = target.toString()) { parametersOf(target) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    PersonTransferScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun PersonTransferScreen(
    state: PersonTransferUiState,
    onIntent: (PersonTransferIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = if (state.isCodeStep) {
                stringResource(Res.string.send_code_title)
            } else {
                stringResource(Res.string.person_title, state.personName)
            },
            onCancel = { onIntent(PersonTransferIntent.CloseClicked) },
            confirmText = null,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 320.dp)) {
                val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
                LoadingPlaceholder(stringResource(Res.string.send_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                if (state.isCodeStep) {
                    PaymentCodeForm(
                        code = state.code,
                        length = state.codeLength,
                        error = state.codeError,
                        isSending = state.isSending,
                        onCodeChange = { onIntent(PersonTransferIntent.CodeChanged(it)) },
                        onNewCode = { onIntent(PersonTransferIntent.NewCodeClicked) },
                    )
                    Problem(state)
                } else {
                    Form(state, onIntent)
                }
            }
        }
    }
}

@Composable
private fun Form(state: PersonTransferUiState, onIntent: (PersonTransferIntent) -> Unit) {
    val askedAmount = state.askedAmount
    if (askedAmount == null) {
        AmountField(state, onIntent)
    } else {
        Text(
            text = state.purchase ?: stringResource(Res.string.person_asked, state.personName),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
        Text(askedAmount, style = PlazaTheme.typography.amountHero, color = PlazaTheme.colors.textPrimary)
    }
    if (state.accounts.isNotEmpty()) {
        SectionHeader(stringResource(Res.string.person_account))
        AccountChips(state.accounts, state.accountId) { onIntent(PersonTransferIntent.AccountSelected(it)) }
    }
    Problem(state)
    Row(
        modifier = Modifier.padding(top = PlazaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
    ) {
        if (askedAmount == null) {
            PlazaButton(
                text = stringResource(Res.string.person_request),
                onClick = { onIntent(PersonTransferIntent.RequestClicked) },
                modifier = Modifier.weight(1f),
                style = PlazaButtonStyle.Secondary,
                enabled = state.canRequest,
            )
        }
        PlazaButton(
            text = stringResource(if (askedAmount == null) Res.string.send_send else Res.string.person_pay),
            onClick = { onIntent(PersonTransferIntent.SendClicked) },
            modifier = Modifier.weight(1f),
            enabled = state.canSend,
        )
    }
    Text(
        text = if (state.purchase == null) {
            stringResource(Res.string.person_note)
        } else {
            stringResource(Res.string.person_held_note, state.personName)
        },
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
    )
}

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun AmountField(state: PersonTransferUiState, onIntent: (PersonTransferIntent) -> Unit) {
    var amount by rememberSaveable { mutableStateOf(state.amount) }
    PlazaTextField(
        value = amount,
        onValueChange = {
            amount = it
            onIntent(PersonTransferIntent.AmountChanged(it))
        },
        label = stringResource(Res.string.send_amount),
        suffix = state.currencyCode,
        errorText = state.amountError?.let { PlazaStrings.amountInputError(it) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}

/** Why nothing can be sent, or wasn't; read out by screen readers when it changes. */
@Composable
private fun Problem(state: PersonTransferUiState) {
    val error = state.error
    val text = when {
        error != null -> errorText(error, state)
        state.isOffline -> stringResource(Res.string.person_error_offline)
        else -> return
    }
    Text(
        text = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = PlazaTheme.typography.body,
        color = PlazaTheme.colors.amountNegative,
    )
}

@Composable
private fun errorText(error: PersonTransferError, state: PersonTransferUiState): String = when (error) {
    PersonTransferError.InsufficientFunds -> stringResource(Res.string.send_error_insufficient)
    PersonTransferError.NoAccount -> stringResource(Res.string.person_error_no_account)
    PersonTransferError.NoAccountInCurrency -> stringResource(Res.string.send_error_no_account, state.currencyCode)
    PersonTransferError.PersonCurrency ->
        stringResource(Res.string.person_error_currency, state.personName, state.currencyCode)
    PersonTransferError.RequestClosed -> stringResource(Res.string.person_error_request_closed)
    PersonTransferError.NotForSale -> stringResource(Res.string.person_error_not_for_sale)
}

private val previewState = PersonTransferUiState(
    personName = "Marta",
    isLoading = false,
    accounts = listOf(
        AccountOption("a", "Regular account", "₴ 48 210,50", "UAH"),
        AccountOption("b", "Currency account", "€ 1 640,00", "EUR"),
    ),
    accountId = "a",
    amount = "350",
    currencyCode = "UAH",
)

@Preview
@Composable
private fun PersonTransferDarkPreview() {
    PlazaTheme(darkTheme = true) { PersonTransferScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun PersonTransferPayRequestPreview() {
    PlazaTheme(darkTheme = false) {
        PersonTransferScreen(previewState.copy(askedAmount = "₴ 350,00", isOffline = true), onIntent = {})
    }
}

@Preview
@Composable
private fun PersonTransferPurchasePreview() {
    PlazaTheme(darkTheme = false) {
        PersonTransferScreen(
            previewState.copy(askedAmount = "₴ 6 500,00", purchase = "City bike with a basket"),
            onIntent = {},
        )
    }
}
