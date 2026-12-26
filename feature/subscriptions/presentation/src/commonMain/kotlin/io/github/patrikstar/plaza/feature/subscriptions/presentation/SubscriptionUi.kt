package io.github.patrikstar.plaza.feature.subscriptions.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.Charge
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeProblem
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeStatus
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionCategory
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number

public enum class PeriodUi { Week, Month, Quarter, Year }

public enum class CategoryUi { Groceries, Dining, Transport, Housing, Health, Entertainment, Shopping, Other }

/**
 * @property amount formatted, for one [period].
 * @property isPaidByCard Plaza pays by itself on the day.
 */
public data class SubscriptionItem(
    val id: String,
    val name: String,
    val amount: String,
    val period: PeriodUi,
    val next: PaymentDayUi,
    val mark: ServiceMarkUi?,
    val isPaidByCard: Boolean = false,
    val problem: ProblemUi? = null,
)

/**
 * Why the last payment from the card failed.
 *
 * @property isRetried Plaza goes on trying.
 */
public data class ProblemUi(val reason: ProblemReasonUi, val isRetried: Boolean)

/** [CardGone]: another card has to be chosen. */
public enum class ProblemReasonUi { NotEnoughMoney, CardFrozen, CardGone, Other }

/**
 * When the next payment is.
 *
 * @property daysLeft `0` is today.
 * @property month `1..12`.
 * @property isThisYear the year needs no words then.
 */
public data class PaymentDayUi(
    val daysLeft: Int,
    val day: Int,
    val month: Int,
    val year: Int,
    val isThisYear: Boolean,
)

/**
 * How a service of the catalogue is recognized.
 *
 * @property serviceId a UI may have an icon for it; otherwise it shows the first letter of the name.
 * @property color of the brand, as `0xRRGGBB`.
 */
public data class ServiceMarkUi(val serviceId: String, val color: Int)

internal fun Subscription.toItem(formatter: MoneyFormatter, today: LocalDate) = SubscriptionItem(
    id = id.value,
    name = name,
    amount = formatter.formatAbsolute(price),
    period = period.toUi(),
    next = PaymentDayUi(
        daysLeft = today.daysUntil(nextOn),
        day = nextOn.day,
        month = nextOn.month.number,
        year = nextOn.year,
        isThisYear = nextOn.year == today.year,
    ),
    mark = service?.toMark(),
    isPaidByCard = cardId != null,
    problem = problemOn(today)?.toUi(),
)

internal fun Charge.toUi() = ProblemUi(
    reason = when (problem) {
        ChargeProblem.NotEnoughMoney -> ProblemReasonUi.NotEnoughMoney
        ChargeProblem.CardFrozen -> ProblemReasonUi.CardFrozen
        ChargeProblem.CardGone -> ProblemReasonUi.CardGone
        null -> ProblemReasonUi.Other
    },
    isRetried = status == ChargeStatus.Failed,
)

internal fun SubscriptionService.toMark() = ServiceMarkUi(id, color)

internal fun BillingPeriod.toUi(): PeriodUi = when (this) {
    BillingPeriod.Week -> PeriodUi.Week
    BillingPeriod.Month -> PeriodUi.Month
    BillingPeriod.Quarter -> PeriodUi.Quarter
    BillingPeriod.Year -> PeriodUi.Year
}

internal fun PeriodUi.toDomain(): BillingPeriod = when (this) {
    PeriodUi.Week -> BillingPeriod.Week
    PeriodUi.Month -> BillingPeriod.Month
    PeriodUi.Quarter -> BillingPeriod.Quarter
    PeriodUi.Year -> BillingPeriod.Year
}

internal fun SubscriptionCategory.toUi(): CategoryUi = when (this) {
    SubscriptionCategory.Groceries -> CategoryUi.Groceries
    SubscriptionCategory.Dining -> CategoryUi.Dining
    SubscriptionCategory.Transport -> CategoryUi.Transport
    SubscriptionCategory.Housing -> CategoryUi.Housing
    SubscriptionCategory.Health -> CategoryUi.Health
    SubscriptionCategory.Entertainment -> CategoryUi.Entertainment
    SubscriptionCategory.Shopping -> CategoryUi.Shopping
    SubscriptionCategory.Other -> CategoryUi.Other
}

internal fun CategoryUi.toDomain(): SubscriptionCategory = when (this) {
    CategoryUi.Groceries -> SubscriptionCategory.Groceries
    CategoryUi.Dining -> SubscriptionCategory.Dining
    CategoryUi.Transport -> SubscriptionCategory.Transport
    CategoryUi.Housing -> SubscriptionCategory.Housing
    CategoryUi.Health -> SubscriptionCategory.Health
    CategoryUi.Entertainment -> SubscriptionCategory.Entertainment
    CategoryUi.Shopping -> SubscriptionCategory.Shopping
    CategoryUi.Other -> SubscriptionCategory.Other
}
