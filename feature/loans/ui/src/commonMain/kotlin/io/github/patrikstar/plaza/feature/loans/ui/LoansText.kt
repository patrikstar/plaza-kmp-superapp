package io.github.patrikstar.plaza.feature.loans.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanRejectionUi
import io.github.patrikstar.plaza.feature.loans.ui.resources.Res
import io.github.patrikstar.plaza.feature.loans.ui.resources.cost_monthly
import io.github.patrikstar.plaza.feature.loans.ui.resources.cost_total
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate
import io.github.patrikstar.plaza.feature.loans.ui.resources.rate_a_year
import io.github.patrikstar.plaza.feature.loans.ui.resources.rejection_account
import io.github.patrikstar.plaza.feature.loans.ui.resources.rejection_income
import io.github.patrikstar.plaza.feature.loans.ui.resources.rejection_not_working
import io.github.patrikstar.plaza.feature.loans.ui.resources.rejection_other
import io.github.patrikstar.plaza.feature.loans.ui.resources.rejection_overdue
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun rejectionText(reason: LoanRejectionUi): String = stringResource(
    when (reason) {
        LoanRejectionUi.OverdueLoan -> Res.string.rejection_overdue
        LoanRejectionUi.NotWorking -> Res.string.rejection_not_working
        LoanRejectionUi.IncomeTooLow -> Res.string.rejection_income
        LoanRejectionUi.AccountClosed -> Res.string.rejection_account
        LoanRejectionUi.Other -> Res.string.rejection_other
    },
)

/** What a loan costs, with its [rate] a year. */
@Composable
internal fun CostCard(cost: LoanCostUi, rate: String, modifier: Modifier = Modifier) {
    PlazaCard(modifier.fillMaxWidth()) {
        LabeledAmount(
            label = stringResource(Res.string.cost_monthly),
            formattedAmount = cost.monthly,
            direction = AmountDirection.Neutral,
            size = AmountSize.Hero,
            horizontalAlignment = Alignment.Start,
        )
        Line(stringResource(Res.string.cost_total), cost.total)
        Line(stringResource(Res.string.rate), stringResource(Res.string.rate_a_year, rate))
    }
}

@Composable
internal fun Line(label: String, value: String) =
    PlazaLabeledText(label, value, Modifier.padding(vertical = PlazaSpacing.xs))
