package io.github.patrikstar.plaza.feature.transfers.ui.payment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.LocalTimeUi
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentDetailsIntent
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentDetailsUiState
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentDetailsViewModel
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.feature.transfers.ui.dateTimeText
import io.github.patrikstar.plaza.feature.transfers.ui.paymentStatusText
import io.github.patrikstar.plaza.feature.transfers.ui.resources.Res
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_account
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_completed_body
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_done
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_from
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_held_body
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_in_split
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_loading
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_open_split
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_pending_body
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_purpose
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_rejected_body
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_returned_body
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_sent_at
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_settled_at
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_split
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_title
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_to
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun PaymentDetailsRoute(
    paymentId: String,
    modifier: Modifier = Modifier,
    viewModel: PaymentDetailsViewModel = koinViewModel(key = paymentId) { parametersOf(paymentId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    PaymentDetailsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun PaymentDetailsScreen(
    state: PaymentDetailsUiState,
    onIntent: (PaymentDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.payment_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(PaymentDetailsIntent.DoneClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.payment_loading), contentPadding) {
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(bottom = PlazaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            ) {
                Status(state)
                PlazaCard(Modifier.fillMaxWidth()) {
                    Line(stringResource(Res.string.payment_to), state.recipientName)
                    Line(stringResource(Res.string.payment_account), state.recipientAccount)
                    Line(stringResource(Res.string.payment_from), state.fromAccountName)
                    state.purpose?.let { Line(stringResource(Res.string.payment_purpose), it) }
                    state.sentAt?.let { Line(stringResource(Res.string.payment_sent_at), dateTimeText(it)) }
                    state.settledAt?.let { Line(stringResource(Res.string.payment_settled_at), dateTimeText(it)) }
                    state.splitGroupName?.let { Line(stringResource(Res.string.payment_in_split), it) }
                }
                if (state.canSplit || state.splitGroupName != null) {
                    PlazaButton(
                        text = stringResource(
                            if (state.canSplit) Res.string.payment_split else Res.string.payment_open_split,
                        ),
                        onClick = { onIntent(PaymentDetailsIntent.SplitClicked) },
                        modifier = Modifier.fillMaxWidth(),
                        style = PlazaButtonStyle.Secondary,
                    )
                }
                PlazaButton(
                    text = stringResource(Res.string.payment_done),
                    onClick = { onIntent(PaymentDetailsIntent.DoneClicked) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The status in words, never color alone (ADR-010); read out when the recipient's bank answers. */
@Composable
private fun Status(state: PaymentDetailsUiState) {
    PlazaCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        AmountText(
            formattedAmount = state.amount,
            direction = AmountDirection.Neutral,
            accessibilityLabel = state.amount,
            size = AmountSize.Hero,
        )
        Text(
            text = paymentStatusText(state.status),
            style = PlazaTheme.typography.label,
            color = when (state.status) {
                PaymentStatusUi.Pending, PaymentStatusUi.Held, PaymentStatusUi.Returned ->
                    PlazaTheme.colors.textSecondary
                PaymentStatusUi.Completed -> PlazaTheme.colors.amountPositive
                PaymentStatusUi.RejectedAccountClosed -> PlazaTheme.colors.amountNegative
            },
        )
        if (state.status == PaymentStatusUi.Pending) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xs))
        }
        Text(
            text = when (state.status) {
                PaymentStatusUi.Pending -> stringResource(Res.string.payment_pending_body)
                PaymentStatusUi.Held -> stringResource(Res.string.payment_held_body, state.recipientName)
                PaymentStatusUi.Completed -> stringResource(Res.string.payment_completed_body)
                PaymentStatusUi.RejectedAccountClosed ->
                    stringResource(Res.string.payment_rejected_body, state.fromAccountName)
                PaymentStatusUi.Returned -> stringResource(Res.string.payment_returned_body, state.fromAccountName)
            },
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun Line(label: String, value: String) =
    PlazaLabeledText(label, value, Modifier.padding(vertical = PlazaSpacing.xs))

private val previewState = PaymentDetailsUiState(
    isLoading = false,
    amount = "₴ 1 200,00",
    recipientName = "Olena Kovalenko",
    recipientAccount = "UA32 … 9876",
    fromAccountName = "Regular account",
    purpose = "Split · Weekend in Lviv",
    sentAt = LocalTimeUi(2026, 12, 20, 14, 5),
)

@Preview
@Composable
private fun PaymentPendingPreview() {
    PlazaTheme(darkTheme = true) { PaymentDetailsScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun PaymentCanBeSplitPreview() {
    PlazaTheme(darkTheme = true) {
        PaymentDetailsScreen(
            state = previewState.copy(
                status = PaymentStatusUi.Completed,
                purpose = "Dinner",
                settledAt = LocalTimeUi(2026, 12, 20, 14, 5),
                canSplit = true,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun PaymentRejectedPreview() {
    PlazaTheme(darkTheme = false) {
        PaymentDetailsScreen(
            state = previewState.copy(
                status = PaymentStatusUi.RejectedAccountClosed,
                settledAt = LocalTimeUi(2026, 12, 20, 14, 5),
            ),
            onIntent = {},
        )
    }
}
