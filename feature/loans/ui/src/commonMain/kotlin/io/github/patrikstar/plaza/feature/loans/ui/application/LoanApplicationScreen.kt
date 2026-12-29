package io.github.patrikstar.plaza.feature.loans.ui.application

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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanRejectionUi
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanAnswerUi
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationDialog
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationIntent
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationUiState
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationViewModel
import io.github.patrikstar.plaza.feature.loans.ui.CostCard
import io.github.patrikstar.plaza.feature.loans.ui.Line
import io.github.patrikstar.plaza.feature.loans.ui.rejectionText
import io.github.patrikstar.plaza.feature.loans.ui.resources.Res
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_accept
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_apply_again
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_approved_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_approved_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_asked_for
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_decline
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_declined_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_declined_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_expired_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_expired_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_loading
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_months
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_offer_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_offer_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_open_loan
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_pending_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_pending_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_rejected_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_sent_on
import io.github.patrikstar.plaza.feature.loans.ui.resources.application_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_months_value
import io.github.patrikstar.plaza.feature.loans.ui.resources.cost_monthly
import io.github.patrikstar.plaza.feature.loans.ui.resources.decline_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.decline_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_gone_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_gone_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_no_account_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_no_account_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_overdue_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.offer_overdue_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate_a_year
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun LoanApplicationRoute(
    route: LoansRoute.Application,
    modifier: Modifier = Modifier,
    viewModel: LoanApplicationViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    LoanApplicationScreen(
        state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is LoanApplicationDialog) ApplicationDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun ApplicationDialog(
    dialog: LoanApplicationDialog,
    onIntent: (LoanApplicationIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        LoanApplicationDialog.ConfirmDecline -> ConfirmDialog(
            title = stringResource(Res.string.decline_title),
            body = stringResource(Res.string.decline_body),
            confirmText = stringResource(Res.string.application_decline),
            onConfirm = { onIntent(LoanApplicationIntent.DeclineConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        LoanApplicationDialog.OfferGone -> MessageDialog(
            title = stringResource(Res.string.offer_gone_title),
            body = stringResource(Res.string.offer_gone_body),
            onDismiss = onDismiss,
        )
        LoanApplicationDialog.OverdueLoan -> MessageDialog(
            title = stringResource(Res.string.offer_overdue_title),
            body = stringResource(Res.string.offer_overdue_body),
            onDismiss = onDismiss,
        )
        LoanApplicationDialog.NoAccount -> MessageDialog(
            title = stringResource(Res.string.offer_no_account_title),
            body = stringResource(Res.string.offer_no_account_body),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun LoanApplicationScreen(
    state: LoanApplicationUiState,
    onIntent: (LoanApplicationIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.application_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(LoanApplicationIntent.BackClicked) },
    ) { contentPadding ->
        val answer = state.answer
        if (state.isLoading || answer == null) {
            LoadingPlaceholder(stringResource(Res.string.application_loading), contentPadding) {
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            ) {
                Answer(answer)
                if (answer is LoanAnswerUi.Offer) CostCard(answer.cost, state.rate)
                Actions(answer, onIntent)
                Request(state)
            }
        }
    }
}

/** In words, never color alone (ADR-010); read out when the bank answers. */
@Composable
private fun Answer(answer: LoanAnswerUi) {
    PlazaCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            text = stringResource(
                when (answer) {
                    LoanAnswerUi.Pending -> Res.string.application_pending_title
                    LoanAnswerUi.Approved -> Res.string.application_approved_title
                    is LoanAnswerUi.Offer -> Res.string.application_offer_title
                    is LoanAnswerUi.Rejected -> Res.string.application_rejected_title
                    LoanAnswerUi.Declined -> Res.string.application_declined_title
                    LoanAnswerUi.Expired -> Res.string.application_expired_title
                },
            ),
            style = PlazaTheme.typography.title,
            color = when (answer) {
                LoanAnswerUi.Approved -> PlazaTheme.colors.amountPositive
                is LoanAnswerUi.Rejected -> PlazaTheme.colors.amountNegative
                else -> PlazaTheme.colors.textPrimary
            },
        )
        if (answer is LoanAnswerUi.Offer) {
            AmountText(
                formattedAmount = answer.amount,
                direction = AmountDirection.Neutral,
                accessibilityLabel = answer.amount,
                size = AmountSize.Hero,
            )
        }
        if (answer == LoanAnswerUi.Pending) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xs))
        }
        Text(
            text = when (answer) {
                LoanAnswerUi.Pending -> stringResource(Res.string.application_pending_body)
                LoanAnswerUi.Approved -> stringResource(Res.string.application_approved_body)
                is LoanAnswerUi.Offer ->
                    stringResource(Res.string.application_offer_body, PlazaStrings.shortDate(answer.endsOn))
                is LoanAnswerUi.Rejected -> rejectionText(answer.reason)
                LoanAnswerUi.Declined -> stringResource(Res.string.application_declined_body)
                LoanAnswerUi.Expired -> stringResource(Res.string.application_expired_body)
            },
            style = PlazaTheme.typography.body,
        )
    }
}

@Composable
private fun Actions(answer: LoanAnswerUi, onIntent: (LoanApplicationIntent) -> Unit) {
    when (answer) {
        LoanAnswerUi.Pending -> Unit
        LoanAnswerUi.Approved -> PlazaButton(
            text = stringResource(Res.string.application_open_loan),
            onClick = { onIntent(LoanApplicationIntent.OpenLoanClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
        is LoanAnswerUi.Offer -> {
            PlazaButton(
                text = stringResource(Res.string.application_accept, answer.amount),
                onClick = { onIntent(LoanApplicationIntent.AcceptClicked) },
                modifier = Modifier.fillMaxWidth(),
            )
            PlazaButton(
                text = stringResource(Res.string.application_decline),
                onClick = { onIntent(LoanApplicationIntent.DeclineClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = PlazaButtonStyle.Secondary,
            )
        }
        is LoanAnswerUi.Rejected, LoanAnswerUi.Declined, LoanAnswerUi.Expired -> PlazaButton(
            text = stringResource(Res.string.application_apply_again),
            onClick = { onIntent(LoanApplicationIntent.ApplyAgainClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Request(state: LoanApplicationUiState) {
    PlazaCard(Modifier.fillMaxWidth()) {
        Line(stringResource(Res.string.application_asked_for), state.amount)
        Line(
            stringResource(Res.string.application_months),
            stringResource(Res.string.apply_months_value, state.months),
        )
        Line(stringResource(Res.string.rate), stringResource(Res.string.rate_a_year, state.rate))
        state.cost?.let { Line(stringResource(Res.string.cost_monthly), it.monthly) }
        state.sentOn?.let { Line(stringResource(Res.string.application_sent_on), PlazaStrings.longDate(it)) }
    }
}

private val previewState = LoanApplicationUiState(
    isLoading = false,
    amount = "₴ 60 000,00",
    months = 12,
    rate = "24%",
    cost = LoanCostUi("₴ 5 673,58", "₴ 68 082,91"),
    sentOn = DateUi(2026, 12, 29),
    answer = LoanAnswerUi.Pending,
)

@Preview
@Composable
private fun LoanApplicationPendingPreview() {
    PlazaTheme(darkTheme = true) { LoanApplicationScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun LoanApplicationOfferPreview() {
    PlazaTheme(darkTheme = true) {
        LoanApplicationScreen(
            state = previewState.copy(
                cost = null,
                answer = LoanAnswerUi.Offer(
                    amount = "₴ 42 000,00",
                    cost = LoanCostUi("₴ 3 971,51", "₴ 47 658,06"),
                    endsOn = DateUi(2027, 1, 5),
                ),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun LoanApplicationApprovedPreview() {
    PlazaTheme(darkTheme = false) {
        LoanApplicationScreen(previewState.copy(cost = null, answer = LoanAnswerUi.Approved), onIntent = {})
    }
}

@Preview
@Composable
private fun LoanApplicationRejectedPreview() {
    PlazaTheme(darkTheme = false) {
        LoanApplicationScreen(
            state = previewState.copy(cost = null, answer = LoanAnswerUi.Rejected(LoanRejectionUi.IncomeTooLow)),
            onIntent = {},
        )
    }
}
