package io.github.patrikstar.plaza.feature.loans.ui.loan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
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
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanDialog
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanIntent
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanPaymentItem
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanPaymentStatusUi
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanStatusUi
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanUiState
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanViewModel
import io.github.patrikstar.plaza.feature.loans.ui.Line
import io.github.patrikstar.plaza.feature.loans.ui.resources.Res
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_amount
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_automatic
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_due_today
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_loading
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_next
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_overdue
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_overdue_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_owed
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_pay_due
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_pay_off
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_payments
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_repaid
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_started_on
import io.github.patrikstar.plaza.feature.loans.ui.resources.loan_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.no_money_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.no_money_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.pay_off_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.pay_off_confirm
import io.github.patrikstar.plaza.feature.loans.ui.resources.pay_off_new_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.pay_off_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_due
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_next
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_number
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_overdue
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_paid
import io.github.patrikstar.plaza.feature.loans.ui.resources.payment_planned
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate_a_year
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun LoanRoute(
    route: LoansRoute.Loan,
    modifier: Modifier = Modifier,
    viewModel: LoanViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    LoanScreen(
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
            when (val asked = dialog as? LoanDialog) {
                is LoanDialog.ConfirmPayOff -> ConfirmPayOff(asked, viewModel::onIntent, onDismiss)
                LoanDialog.NotEnoughMoney -> MessageDialog(
                    title = stringResource(Res.string.no_money_title),
                    body = stringResource(Res.string.no_money_body),
                    onDismiss = onDismiss,
                )
                null -> Unit
            }
        },
    )
}

@Composable
private fun ConfirmPayOff(dialog: LoanDialog.ConfirmPayOff, onIntent: (LoanIntent) -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(Res.string.pay_off_title),
        body = stringResource(
            if (dialog.isNew) Res.string.pay_off_new_body else Res.string.pay_off_body,
            dialog.amount,
        ),
        confirmText = stringResource(Res.string.pay_off_confirm),
        onConfirm = { onIntent(LoanIntent.PayOffConfirmed) },
        onDismiss = onDismiss,
    )
}

@Composable
internal fun LoanScreen(
    state: LoanUiState,
    onIntent: (LoanIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.loan_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(LoanIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.loan_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            // At most 36 payments: nothing to be lazy about.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            ) {
                Summary(state)
                state.due?.let { due ->
                    PlazaButton(
                        text = stringResource(Res.string.loan_pay_due, due),
                        onClick = { onIntent(LoanIntent.PayDueClicked) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.canPayOff) {
                    PlazaButton(
                        text = stringResource(Res.string.loan_pay_off),
                        onClick = { onIntent(LoanIntent.PayOffClicked) },
                        modifier = Modifier.fillMaxWidth(),
                        style = PlazaButtonStyle.Secondary,
                    )
                    PlazaCaption(stringResource(Res.string.loan_automatic))
                }
                PlazaCard(Modifier.fillMaxWidth()) {
                    Line(stringResource(Res.string.loan_amount), state.amount)
                    Line(stringResource(Res.string.rate), stringResource(Res.string.rate_a_year, state.rate))
                    state.startedOn?.let {
                        Line(stringResource(Res.string.loan_started_on), PlazaStrings.longDate(it))
                    }
                }
                SectionHeader(stringResource(Res.string.loan_payments))
                PlazaCard(Modifier.fillMaxWidth()) { state.payments.forEach { PaymentRow(it) } }
            }
        }
    }
}

/** In words, never color alone (ADR-010); read out when a payment changes it. */
@Composable
private fun Summary(state: LoanUiState) {
    PlazaCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        LabeledAmount(
            label = stringResource(Res.string.loan_owed),
            formattedAmount = state.owed,
            direction = AmountDirection.Neutral,
            size = AmountSize.Hero,
            horizontalAlignment = Alignment.Start,
        )
        val next = state.next
        when (state.status) {
            LoanStatusUi.OnSchedule -> if (next != null) {
                Text(
                    text = stringResource(Res.string.loan_next, next.amount, PlazaStrings.shortDate(next.on)),
                    style = PlazaTheme.typography.body,
                )
            }
            LoanStatusUi.DueToday -> Text(
                text = stringResource(Res.string.loan_due_today, state.due.orEmpty()),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.statusWarning,
            )
            LoanStatusUi.Overdue -> {
                if (next != null) {
                    Text(
                        text = stringResource(Res.string.loan_overdue, PlazaStrings.shortDate(next.on)),
                        style = PlazaTheme.typography.rowTitle,
                        color = PlazaTheme.colors.amountNegative,
                    )
                }
                Text(
                    text = stringResource(Res.string.loan_overdue_body, state.due.orEmpty()),
                    style = PlazaTheme.typography.body,
                )
            }
            LoanStatusUi.Repaid -> state.repaidOn?.let {
                Text(
                    text = stringResource(Res.string.loan_repaid, PlazaStrings.longDate(it)),
                    style = PlazaTheme.typography.rowTitle,
                    color = PlazaTheme.colors.amountPositive,
                )
            }
        }
    }
}

@Composable
private fun PaymentRow(payment: LoanPaymentItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = PlazaSpacing.xs)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(PlazaStrings.longDate(payment.on), style = PlazaTheme.typography.body)
            Text(
                text = stringResource(Res.string.payment_number, payment.number) + " · " + statusText(payment.status),
                style = PlazaTheme.typography.caption,
                color = when (payment.status) {
                    LoanPaymentStatusUi.Overdue -> PlazaTheme.colors.amountNegative
                    LoanPaymentStatusUi.DueToday -> PlazaTheme.colors.statusWarning
                    else -> PlazaTheme.colors.textSecondary
                },
            )
        }
        AmountText(payment.amount, AmountDirection.Neutral, accessibilityLabel = payment.amount)
    }
}

@Composable
private fun statusText(status: LoanPaymentStatusUi): String = stringResource(
    when (status) {
        LoanPaymentStatusUi.Planned -> Res.string.payment_planned
        LoanPaymentStatusUi.Next -> Res.string.payment_next
        LoanPaymentStatusUi.DueToday -> Res.string.payment_due
        LoanPaymentStatusUi.Overdue -> Res.string.payment_overdue
        LoanPaymentStatusUi.Paid -> Res.string.payment_paid
    },
)

private fun previewPayments(vararg statuses: LoanPaymentStatusUi) = statuses.mapIndexed { index, status ->
    LoanPaymentItem(index + 1, DateUi(2027, index + 1, 5), "₴ 5 673,58", status)
}

private val previewState = LoanUiState(
    isLoading = false,
    amount = "₴ 60 000,00",
    owed = "₴ 51 052,84",
    rate = "24%",
    startedOn = DateUi(2026, 12, 5),
    next = LoanPaymentItem(2, DateUi(2027, 2, 5), "₴ 5 673,58", LoanPaymentStatusUi.Next),
    payoff = "₴ 51 100,00",
    payments = previewPayments(
        LoanPaymentStatusUi.Paid,
        LoanPaymentStatusUi.Next,
        LoanPaymentStatusUi.Planned,
        LoanPaymentStatusUi.Planned,
    ),
)

@Preview
@Composable
private fun LoanPreview() {
    PlazaTheme(darkTheme = true) { LoanScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun LoanOverduePreview() {
    PlazaTheme(darkTheme = false) {
        LoanScreen(
            state = previewState.copy(
                status = LoanStatusUi.Overdue,
                next = LoanPaymentItem(2, DateUi(2027, 2, 5), "₴ 5 673,58", LoanPaymentStatusUi.Overdue),
                due = "₴ 11 347,16",
                payments = previewPayments(
                    LoanPaymentStatusUi.Paid,
                    LoanPaymentStatusUi.Overdue,
                    LoanPaymentStatusUi.DueToday,
                    LoanPaymentStatusUi.Planned,
                ),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun LoanRepaidPreview() {
    PlazaTheme(darkTheme = true) {
        LoanScreen(
            state = previewState.copy(
                status = LoanStatusUi.Repaid,
                owed = "₴ 0,00",
                next = null,
                payments = previewPayments(LoanPaymentStatusUi.Paid, LoanPaymentStatusUi.Paid),
                repaidOn = DateUi(2027, 2, 5),
            ),
            onIntent = {},
        )
    }
}
