package io.github.patrikstar.plaza.feature.subscriptions.contract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class BillingScheduleTest {
    private fun next(firstOn: String, period: String, from: String): String? =
        BillingSchedule.nextOn(LocalDate.parse(firstOn), period, LocalDate.parse(from))?.toString()

    private fun last(firstOn: String, period: String, until: String): String? =
        BillingSchedule.lastOn(LocalDate.parse(firstOn), period, LocalDate.parse(until))?.toString()

    @Test
    fun theFirstOneIsNextUntilItHasPassed() {
        assertEquals("2027-01-10", next("2027-01-10", SubscriptionPeriods.MONTH, "2026-12-26"))
        assertEquals("2027-01-10", next("2027-01-10", SubscriptionPeriods.MONTH, "2027-01-10"))
        assertEquals("2027-02-10", next("2027-01-10", SubscriptionPeriods.MONTH, "2027-01-11"))
    }

    @Test
    fun theLastDayOfAMonthComesBackAfterAShortOne() {
        assertEquals("2027-02-28", next("2027-01-31", SubscriptionPeriods.MONTH, "2027-02-01"))
        assertEquals("2027-02-28", next("2027-01-31", SubscriptionPeriods.MONTH, "2027-02-28"))
        assertEquals("2027-03-31", next("2027-01-31", SubscriptionPeriods.MONTH, "2027-03-01"))
        assertEquals("2027-04-30", next("2027-01-31", SubscriptionPeriods.QUARTER, "2027-02-01"))
    }

    @Test
    fun aLeapDayIsPaidInEveryYear() {
        assertEquals("2025-02-28", next("2024-02-29", SubscriptionPeriods.YEAR, "2024-03-01"))
        assertEquals("2028-02-29", next("2024-02-29", SubscriptionPeriods.YEAR, "2027-03-01"))
    }

    @Test
    fun weeksKeepTheirDay() {
        assertEquals("2026-12-28", next("2026-12-07", SubscriptionPeriods.WEEK, "2026-12-22"))
        assertEquals("2026-12-28", next("2026-12-07", SubscriptionPeriods.WEEK, "2026-12-28"))
    }

    @Test
    fun theLastOneIsNeverAfterTheDay() {
        assertNull(last("2027-01-31", SubscriptionPeriods.MONTH, "2027-01-30"))
        assertEquals("2027-01-31", last("2027-01-31", SubscriptionPeriods.MONTH, "2027-02-27"))
        assertEquals("2027-02-28", last("2027-01-31", SubscriptionPeriods.MONTH, "2027-02-28"))
        assertEquals("2027-02-28", last("2027-01-31", SubscriptionPeriods.MONTH, "2027-03-30"))
        assertEquals("2026-12-28", last("2026-12-07", SubscriptionPeriods.WEEK, "2027-01-03"))
        assertEquals("2025-02-28", last("2024-02-29", SubscriptionPeriods.YEAR, "2026-02-27"))
    }

    @Test
    fun aPeriodOfANewerServerHasNoDate() {
        assertNull(next("2026-12-07", "decade", "2026-12-22"))
    }
}
