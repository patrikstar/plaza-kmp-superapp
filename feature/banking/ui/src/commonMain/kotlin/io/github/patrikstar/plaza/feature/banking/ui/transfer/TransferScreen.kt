package io.github.patrikstar.plaza.feature.banking.ui.transfer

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
import androidx.compose.material3.FilterChip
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.TransferError
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.TransferIntent
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.TransferUiState
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.TransferViewModel
import io.github.patrikstar.plaza.feature.banking.ui.amountErrorText
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_account_chip
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_amount
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_cancel
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_error_insufficient_funds
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_error_rate
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_error_too_small
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_from
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_quoting
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_rate
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_receive
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_send
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_to
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun TransferRoute(
    route: BankingRoute.Transfer,
    modifier: Modifier = Modifier,
    viewModel: TransferViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    TransferScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun TransferScreen(
    state: TransferUiState,
    onIntent: (TransferIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.transfer_title),
            cancelText = stringResource(Res.string.transfer_cancel),
            onCancel = { onIntent(TransferIntent.CloseClicked) },
            confirmText = stringResource(Res.string.transfer_send),
            onConfirm = { onIntent(TransferIntent.SendClicked) },
            confirmEnabled = state.canSend,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 320.dp)) {
                val contentPadding = PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs)
                LoadingPlaceholder(stringResource(Res.string.transfer_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            Form(state, onIntent)
        }
    }
}

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(state: TransferUiState, onIntent: (TransferIntent) -> Unit) {
    var amount by rememberSaveable { mutableStateOf(state.amount) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        SectionHeader(stringResource(Res.string.transfer_from))
        AccountChips(state.accounts, state.fromId) { onIntent(TransferIntent.FromSelected(it)) }
        SectionHeader(stringResource(Res.string.transfer_to))
        AccountChips(state.targets, state.toId) { onIntent(TransferIntent.ToSelected(it)) }
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(TransferIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.transfer_amount),
            modifier = Modifier.padding(top = PlazaSpacing.sm),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        Quote(state)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChips(accounts: List<AccountOption>, selectedId: String?, onSelect: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        accounts.forEach { account ->
            FilterChip(
                selected = account.id == selectedId,
                onClick = { onSelect(account.id) },
                label = { Text(stringResource(Res.string.transfer_account_chip, account.name, account.balance)) },
            )
        }
    }
}

/** What arrives, or why it can't be sent; read out by screen readers when it changes. */
@Composable
private fun Quote(state: TransferUiState) {
    val error = state.error
    val text = when {
        state.isQuoting -> stringResource(Res.string.transfer_quoting)
        error != null -> transferErrorText(error)
        state.receive != null -> stringResource(Res.string.transfer_receive, state.receive.orEmpty())
        else -> return
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            text = text,
            style = PlazaTheme.typography.body,
            color = if (error != null) PlazaTheme.colors.amountNegative else PlazaTheme.colors.textPrimary,
        )
        state.rate?.takeIf { error == null && !state.isQuoting }?.let { rate ->
            Text(
                text = stringResource(Res.string.transfer_rate, rate),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun transferErrorText(error: TransferError): String = stringResource(
    when (error) {
        TransferError.InsufficientFunds -> Res.string.transfer_error_insufficient_funds
        TransferError.AmountTooSmall -> Res.string.transfer_error_too_small
        TransferError.RateUnavailable -> Res.string.transfer_error_rate
    },
)

private val previewState = TransferUiState(
    isLoading = false,
    accounts = listOf(
        AccountOption("a", "Everyday", "₴ 48 210,50", "UAH"),
        AccountOption("b", "Travel", "€ 1 640,00", "EUR"),
        AccountOption("c", "Savings", "₴ 155 000,00", "UAH"),
    ),
    fromId = "a",
    toId = "b",
    amount = "1000",
    currencyCode = "UAH",
    receive = "€ 20,60",
    rate = "1 UAH = 0.0206 EUR",
    canSend = true,
)

@Preview
@Composable
private fun TransferDarkPreview() {
    PlazaTheme(darkTheme = true) { TransferScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun TransferErrorLightPreview() {
    PlazaTheme(darkTheme = false) {
        TransferScreen(
            state = previewState.copy(receive = null, rate = null, error = TransferError.InsufficientFunds),
            onIntent = {},
        )
    }
}
