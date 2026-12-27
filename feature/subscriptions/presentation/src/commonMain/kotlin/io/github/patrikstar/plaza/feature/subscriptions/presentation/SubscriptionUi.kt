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

public enum class BillingPeriodUi { Week, Month, Quarter, Year }

public enum class SubscriptionCategoryUi {
    Groceries,
    Dining,
    Transport,
    Housing,
    Health,
    Entertainment,
    Shopping,
    Other,
}

/**
 * @property amount formatted, for one [period].
 * @property isPaidByCard Plaza pays by itself on the day.
 */
public data class SubscriptionItem(
    val id: String,
    val name: String,
    val amount: String,
    val period: BillingPeriodUi,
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

internal fun BillingPeriod.toUi(): BillingPeriodUi = when (this) {
    BillingPeriod.Week -> BillingPeriodUi.Week
    BillingPeriod.Month -> BillingPeriodUi.Month
    BillingPeriod.Quarter -> BillingPeriodUi.Quarter
    BillingPeriod.Year -> BillingPeriodUi.Year
}

internal fun BillingPeriodUi.toDomain(): BillingPeriod = when (this) {
    BillingPeriodUi.Week -> BillingPeriod.Week
    BillingPeriodUi.Month -> BillingPeriod.Month
    BillingPeriodUi.Quarter -> BillingPeriod.Quarter
    BillingPeriodUi.Year -> BillingPeriod.Year
}

internal fun SubscriptionCategory.toUi(): SubscriptionCategoryUi = when (this) {
    SubscriptionCategory.Groceries -> SubscriptionCategoryUi.Groceries
    SubscriptionCategory.Dining -> SubscriptionCategoryUi.Dining
    SubscriptionCategory.Transport -> SubscriptionCategoryUi.Transport
    SubscriptionCategory.Housing -> SubscriptionCategoryUi.Housing
    SubscriptionCategory.Health -> SubscriptionCategoryUi.Health
    SubscriptionCategory.Entertainment -> SubscriptionCategoryUi.Entertainment
    SubscriptionCategory.Shopping -> SubscriptionCategoryUi.Shopping
    SubscriptionCategory.Other -> SubscriptionCategoryUi.Other
}

internal fun SubscriptionCategoryUi.toDomain(): SubscriptionCategory = when (this) {
    SubscriptionCategoryUi.Groceries -> SubscriptionCategory.Groceries
    SubscriptionCategoryUi.Dining -> SubscriptionCategory.Dining
    SubscriptionCategoryUi.Transport -> SubscriptionCategory.Transport
    SubscriptionCategoryUi.Housing -> SubscriptionCategory.Housing
    SubscriptionCategoryUi.Health -> SubscriptionCategory.Health
    SubscriptionCategoryUi.Entertainment -> SubscriptionCategory.Entertainment
    SubscriptionCategoryUi.Shopping -> SubscriptionCategory.Shopping
    SubscriptionCategoryUi.Other -> SubscriptionCategory.Other
}
