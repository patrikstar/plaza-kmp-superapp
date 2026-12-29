package io.github.patrikstar.plaza.feature.loans.ui.apply

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanRejectionUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanDialog
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanIntent
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanUiState
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LastRejectionUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LoanEmploymentUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LoanObstacle
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LoanTermsUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.RepaidLoanItem
import io.github.patrikstar.plaza.feature.loans.ui.CostCard
import io.github.patrikstar.plaza.feature.loans.ui.rejectionText
import io.github.patrikstar.plaza.feature.loans.ui.resources.Res
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_amount
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_currency
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_employment
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_employment_missing
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_income
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_last_rejection
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_limits
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_loading
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_months
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_months_value
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_note
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_open_loan
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_repaid
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_repaid_on
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_send
import io.github.patrikstar.plaza.feature.loans.ui.resources.apply_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.employment_employed
import io.github.patrikstar.plaza.feature.loans.ui.resources.employment_not_working
import io.github.patrikstar.plaza.feature.loans.ui.resources.employment_retired
import io.github.patrikstar.plaza.feature.loans.ui.resources.employment_self_employed
import io.github.patrikstar.plaza.feature.loans.ui.resources.employment_student
import io.github.patrikstar.plaza.feature.loans.ui.resources.not_possible_body
import io.github.patrikstar.plaza.feature.loans.ui.resources.not_possible_title
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_application
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_application_action
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_loan
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_loan_action
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_no_account
import io.github.patrikstar.plaza.feature.loans.ui.resources.obstacle_no_account_action
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ApplyForLoanRoute(
    modifier: Modifier = Modifier,
    viewModel: ApplyForLoanViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ApplyForLoanScreen(state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog == ApplyForLoanDialog.NotPossibleNow) {
                MessageDialog(
                    title = stringResource(Res.string.not_possible_title),
                    body = stringResource(Res.string.not_possible_body),
                    onDismiss = onDismiss,
                )
            }
        },
    )
}

@Composable
internal fun ApplyForLoanScreen(
    state: ApplyForLoanUiState,
    onIntent: (ApplyForLoanIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.apply_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ApplyForLoanIntent.BackClicked) },
        actionBar = if (state.canApply) {
            {
                PlazaButton(
                    text = stringResource(Res.string.apply_send),
                    onClick = { onIntent(ApplyForLoanIntent.ApplyClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.apply_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                Choice(
                    title = stringResource(Res.string.apply_currency),
                    options = state.currencies,
                    selected = state.currencyCode,
                    text = { it },
                    onSelect = { onIntent(ApplyForLoanIntent.CurrencySelected(it)) },
                )
                val obstacle = state.obstacle
                if (obstacle != null) {
                    ObstacleCard(obstacle, onClick = { onIntent(ApplyForLoanIntent.ObstacleClicked) })
                } else {
                    state.lastRejection?.let { LastRejection(it) }
                    Fields(state, onIntent)
                }
                if (state.repaid.isNotEmpty()) RepaidLoans(state.repaid, onIntent)
            }
        }
    }
}

@Composable
private fun ObstacleCard(obstacle: LoanObstacle, onClick: () -> Unit) {
    PlazaCard(Modifier.fillMaxWidth().padding(top = PlazaSpacing.md)) {
        Text(
            text = stringResource(
                when (obstacle) {
                    LoanObstacle.NoAccount -> Res.string.obstacle_no_account
                    LoanObstacle.LoanOpen -> Res.string.obstacle_loan
                    LoanObstacle.ApplicationOpen -> Res.string.obstacle_application
                },
            ),
            style = PlazaTheme.typography.body,
        )
        PlazaButton(
            text = stringResource(
                when (obstacle) {
                    LoanObstacle.NoAccount -> Res.string.obstacle_no_account_action
                    LoanObstacle.LoanOpen -> Res.string.obstacle_loan_action
                    LoanObstacle.ApplicationOpen -> Res.string.obstacle_application_action
                },
            ),
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LastRejection(rejection: LastRejectionUi) {
    PlazaCard(Modifier.fillMaxWidth().padding(top = PlazaSpacing.md)) {
        Text(
            text = stringResource(Res.string.apply_last_rejection, PlazaStrings.shortDate(rejection.sentOn)),
            style = PlazaTheme.typography.rowTitle,
        )
        Text(
            text = rejectionText(rejection.reason),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun Fields(state: ApplyForLoanUiState, onIntent: (ApplyForLoanIntent) -> Unit) {
    val limits = state.terms?.let { stringResource(Res.string.apply_limits, it.min, it.max) }
    AmountField(
        label = stringResource(Res.string.apply_amount),
        currencyCode = state.currencyCode,
        errorText = state.amountError?.let { PlazaStrings.amountInputError(it) }
            ?: limits?.takeIf { state.isAmountOutOfLimits },
        onChange = { onIntent(ApplyForLoanIntent.AmountChanged(it)) },
        modifier = Modifier.padding(top = PlazaSpacing.md),
    )
    // The error says the same.
    if (limits != null && !state.isAmountOutOfLimits) Note(limits)
    Choice(
        title = stringResource(Res.string.apply_months),
        options = state.monthChoices,
        selected = state.months,
        text = { stringResource(Res.string.apply_months_value, it) },
        onSelect = { onIntent(ApplyForLoanIntent.MonthsSelected(it)) },
    )
    state.cost?.let { cost ->
        CostCard(cost, state.terms?.rate.orEmpty(), Modifier.padding(top = PlazaSpacing.xs))
    }
    AmountField(
        label = stringResource(Res.string.apply_income),
        currencyCode = state.currencyCode,
        errorText = state.incomeError?.let { PlazaStrings.amountInputError(it) },
        onChange = { onIntent(ApplyForLoanIntent.IncomeChanged(it)) },
        modifier = Modifier.padding(top = PlazaSpacing.md),
    )
    Choice(
        title = stringResource(Res.string.apply_employment),
        options = LoanEmploymentUi.entries,
        selected = state.employment,
        text = { employmentText(it) },
        onSelect = { choice -> choice?.let { onIntent(ApplyForLoanIntent.EmploymentSelected(it)) } },
    )
    if (state.isEmploymentMissing) {
        Text(
            text = stringResource(Res.string.apply_employment_missing),
            modifier = Modifier.padding(start = PlazaSpacing.xxs),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.amountNegative,
        )
    }
    Note(stringResource(Res.string.apply_note))
}

@Composable
private fun RepaidLoans(loans: List<RepaidLoanItem>, onIntent: (ApplyForLoanIntent) -> Unit) {
    SectionHeader(stringResource(Res.string.apply_repaid))
    PlazaRowGroup(loans) { loan ->
        val repaidOn = stringResource(Res.string.apply_repaid_on, PlazaStrings.longDate(loan.repaidOn))
        PlazaGroupedRow(
            title = loan.amount,
            subtitle = repaidOn,
            onClick = { onIntent(ApplyForLoanIntent.RepaidLoanClicked(loan.id)) },
            onClickLabel = stringResource(Res.string.apply_open_loan),
            contentDescription = "${loan.amount}, $repaidOn",
        )
    }
}

@Composable
private fun employmentText(employment: LoanEmploymentUi?): String = when (employment) {
    LoanEmploymentUi.Employed -> stringResource(Res.string.employment_employed)
    LoanEmploymentUi.SelfEmployed -> stringResource(Res.string.employment_self_employed)
    LoanEmploymentUi.Retired -> stringResource(Res.string.employment_retired)
    LoanEmploymentUi.Student -> stringResource(Res.string.employment_student)
    LoanEmploymentUi.NotWorking -> stringResource(Res.string.employment_not_working)
    null -> ""
}

@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    SectionHeader(title)
    PlazaChipRow {
        options.forEach { option -> PlazaFilterChip(text(option), option == selected) { onSelect(option) } }
    }
}

@Composable
private fun Note(text: String) = PlazaCaption(text, Modifier.padding(start = PlazaSpacing.xxs))

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun AmountField(
    label: String,
    currencyCode: String,
    errorText: String?,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf("") }
    PlazaTextField(
        value = text,
        onValueChange = {
            text = it
            onChange(it)
        },
        label = label,
        modifier = modifier,
        errorText = errorText,
        suffix = currencyCode,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}

private val previewState = ApplyForLoanUiState(
    isLoading = false,
    currencies = listOf("UAH", "EUR", "USD"),
    currencyCode = "UAH",
    terms = LoanTermsUi("24%", "₴ 5 000,00", "₴ 500 000,00"),
    monthChoices = listOf(6, 12, 24, 36),
    months = 12,
    employment = LoanEmploymentUi.Employed,
    cost = LoanCostUi("₴ 5 673,58", "₴ 68 082,91"),
)

@Preview
@Composable
private fun ApplyForLoanPreview() {
    PlazaTheme(darkTheme = true) { ApplyForLoanScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ApplyForLoanAfterRejectionPreview() {
    PlazaTheme(darkTheme = false) {
        ApplyForLoanScreen(
            state = previewState.copy(
                employment = null,
                cost = null,
                lastRejection = LastRejectionUi(LoanRejectionUi.IncomeTooLow, DateUi(2026, 12, 20)),
                isAmountOutOfLimits = true,
                isEmploymentMissing = true,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun ApplyForLoanObstaclePreview() {
    PlazaTheme(darkTheme = true) {
        ApplyForLoanScreen(
            state = previewState.copy(
                obstacle = LoanObstacle.LoanOpen,
                repaid = listOf(RepaidLoanItem("1", "₴ 20 000,00", DateUi(2026, 9, 1))),
            ),
            onIntent = {},
        )
    }
}
