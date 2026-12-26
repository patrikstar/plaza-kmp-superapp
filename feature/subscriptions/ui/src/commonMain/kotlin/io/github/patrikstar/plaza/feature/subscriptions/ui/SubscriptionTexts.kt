package io.github.patrikstar.plaza.feature.subscriptions.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.feature.subscriptions.presentation.BillingPeriodUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.PaymentDayUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemReasonUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionCategoryUi
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_dining
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_entertainment
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_groceries
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_health
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_housing
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_other
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_shopping
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.category_transport
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.day_and_month
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.day_today
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.day_tomorrow
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_choice_month
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_choice_quarter
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_choice_week
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_choice_year
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_month
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_quarter
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_week
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.period_year
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.problem_frozen
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.problem_gone
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.problem_not_enough
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.problem_other
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.problem_retried
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun categoryText(category: SubscriptionCategoryUi): String = stringResource(
    when (category) {
        SubscriptionCategoryUi.Groceries -> Res.string.category_groceries
        SubscriptionCategoryUi.Dining -> Res.string.category_dining
        SubscriptionCategoryUi.Transport -> Res.string.category_transport
        SubscriptionCategoryUi.Housing -> Res.string.category_housing
        SubscriptionCategoryUi.Health -> Res.string.category_health
        SubscriptionCategoryUi.Entertainment -> Res.string.category_entertainment
        SubscriptionCategoryUi.Shopping -> Res.string.category_shopping
        SubscriptionCategoryUi.Other -> Res.string.category_other
    },
)

/** After an amount: "per month". */
@Composable
internal fun periodText(period: BillingPeriodUi): String = stringResource(
    when (period) {
        BillingPeriodUi.Week -> Res.string.period_week
        BillingPeriodUi.Month -> Res.string.period_month
        BillingPeriodUi.Quarter -> Res.string.period_quarter
        BillingPeriodUi.Year -> Res.string.period_year
    },
)

/** On its own: "Month". */
@Composable
internal fun periodChoiceText(period: BillingPeriodUi): String = stringResource(
    when (period) {
        BillingPeriodUi.Week -> Res.string.period_choice_week
        BillingPeriodUi.Month -> Res.string.period_choice_month
        BillingPeriodUi.Quarter -> Res.string.period_choice_quarter
        BillingPeriodUi.Year -> Res.string.period_choice_year
    },
)

@Composable
internal fun dayText(day: PaymentDayUi): String = when {
    day.daysLeft == 0 -> stringResource(Res.string.day_today)
    day.daysLeft == 1 -> stringResource(Res.string.day_tomorrow)
    day.isThisYear -> stringResource(Res.string.day_and_month, day.day, PlazaStrings.monthInDate(day.month))
    else -> PlazaStrings.longDate(day.day, day.month, day.year)
}

@Composable
internal fun problemText(problem: ProblemUi): String {
    val reason = stringResource(
        when (problem.reason) {
            ProblemReasonUi.NotEnoughMoney -> Res.string.problem_not_enough
            ProblemReasonUi.CardFrozen -> Res.string.problem_frozen
            ProblemReasonUi.CardGone -> Res.string.problem_gone
            ProblemReasonUi.Other -> Res.string.problem_other
        },
    )
    return if (problem.isRetried) stringResource(Res.string.problem_retried, reason) else reason
}

/** One choice of several, as a chip with nothing but text. */
@Composable
internal fun TextChip(text: String, selected: Boolean, onClick: () -> Unit) {
    PlazaFilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}
