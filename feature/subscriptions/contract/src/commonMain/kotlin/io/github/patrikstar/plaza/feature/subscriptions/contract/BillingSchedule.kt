package io.github.patrikstar.plaza.feature.subscriptions.contract

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

/**
 * When a subscription is paid. One rule for the server and the apps, or they would name different days (ADR-052). Every date is
 * counted from the first one, never from the last: the 31st becomes 28 February, and then 31 March again.
 */
public object BillingSchedule {
    /**
     * The first payment that isn't before [from].
     *
     * @param period one of [SubscriptionPeriods]; `null` comes back for any other.
     */
    public fun nextOn(firstOn: LocalDate, period: String, from: LocalDate): LocalDate? {
        val step = stepOf(period) ?: return null
        if (from <= firstOn) return firstOn
        val passed = when (step) {
            is DateTimeUnit.DayBased -> firstOn.daysUntil(from) / step.days
            is DateTimeUnit.MonthBased -> firstOn.monthsUntil(from) / step.months
        }
        // The last one that has passed or is today, then the ones after it.
        return generateSequence(passed) { it + 1 }.map { firstOn.plus(it, step) }.first { it >= from }
    }

    /** The last payment up to [until]; `null` before the first one, and for an unknown [period]. */
    public fun lastOn(firstOn: LocalDate, period: String, until: LocalDate): LocalDate? {
        val step = stepOf(period) ?: return null
        if (until < firstOn) return null
        val passed = when (step) {
            is DateTimeUnit.DayBased -> firstOn.daysUntil(until) / step.days
            is DateTimeUnit.MonthBased -> firstOn.monthsUntil(until) / step.months
        }
        // From the 31st to 28 February no whole month has passed, and yet it is a payment.
        return listOf(passed + 1, passed).map { firstOn.plus(it, step) }.first { it <= until }
    }

    private fun stepOf(period: String): DateTimeUnit.DateBased? = when (period) {
        SubscriptionPeriods.WEEK -> DateTimeUnit.WEEK
        SubscriptionPeriods.MONTH -> DateTimeUnit.MONTH
        SubscriptionPeriods.QUARTER -> DateTimeUnit.QUARTER
        SubscriptionPeriods.YEAR -> DateTimeUnit.YEAR
        else -> null
    }
}
