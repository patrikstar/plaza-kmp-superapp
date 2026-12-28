package io.github.patrikstar.plaza.feature.accounts.ui.cardpayment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment.CardPaymentIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment.CardPaymentUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment.CardPaymentViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.ui.dayHeaderText
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_close
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_loading
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_open_split
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_split
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_when
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_payment_with
import io.github.patrikstar.plaza.feature.accounts.ui.resources.date_time
import io.github.patrikstar.plaza.feature.accounts.ui.resources.in_split
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_card_payment
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun CardPaymentRoute(
    transactionId: String,
    modifier: Modifier = Modifier,
    viewModel: CardPaymentViewModel = koinViewModel(key = transactionId) { parametersOf(transactionId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CardPaymentScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun CardPaymentScreen(
    state: CardPaymentUiState,
    onIntent: (CardPaymentIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = state.merchant,
            cancelText = stringResource(Res.string.card_payment_close),
            onCancel = { onIntent(CardPaymentIntent.CloseClicked) },
            confirmText = null,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 240.dp)) {
                LoadingPlaceholder(
                    stringResource(Res.string.card_payment_loading),
                    PaddingValues(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
                ) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Payment(state, onIntent)
        }
    }
}

@Composable
private fun Payment(state: CardPaymentUiState, onIntent: (CardPaymentIntent) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
    ) {
        AmountText(
            formattedAmount = state.amount,
            direction = AmountDirection.Neutral,
            accessibilityLabel = state.amount,
            size = AmountSize.Hero,
        )
        PlazaLabeledText(
            stringResource(Res.string.card_payment_with),
            stringResource(Res.string.kind_card_payment, state.cardLast4),
        )
        state.day?.let { day ->
            PlazaLabeledText(
                stringResource(Res.string.card_payment_when),
                stringResource(Res.string.date_time, dayHeaderText(day), clockTime(state.hour, state.minute)),
            )
        }
        state.splitGroupName?.let { PlazaLabeledText(stringResource(Res.string.in_split), it) }
        PlazaButton(
            text = stringResource(
                if (state.splitGroupName == null) Res.string.card_payment_split else Res.string.card_payment_open_split,
            ),
            onClick = { onIntent(CardPaymentIntent.SplitClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val previewState = CardPaymentUiState(
    isLoading = false,
    merchant = "Corner Bistro",
    amount = "€ 32,50",
    cardLast4 = "4821",
    day = HistoryItem.DayHeader(2026, 12, 27, isToday = false, isYesterday = true),
    hour = 19,
    minute = 40,
)

@Preview
@Composable
private fun CardPaymentDarkPreview() {
    PlazaTheme(darkTheme = true) { CardPaymentScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CardPaymentInSplitLightPreview() {
    PlazaTheme(darkTheme = false) {
        CardPaymentScreen(state = previewState.copy(splitGroupName = "Weekend in Lviv"), onIntent = {})
    }
}
