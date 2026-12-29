package io.github.patrikstar.plaza.feature.loans.contract

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus

/**
 * What a loan costs and when it is paid (ADR-055): equal monthly payments, only whole minor units. One rule for the server, which
 * takes the payments, and the apps, which show them before anything is sent.
 */
public object LoanSchedule {
    /** The bank's day is Kyiv's, wherever the phone is. By the older name: not every phone knows the new one. */
    public val TIME_ZONE: TimeZone = TimeZoneContext.System.get("Europe/Kiev")

    /**
     * The smallest payment that is never followed by a bigger one: the last month only takes what is left.
     *
     * @param rateBasisPoints a year, in hundredths of a percent.
     */
    public fun paymentMinor(amountMinor: Long, rateBasisPoints: Int, months: Int): Long {
        require(amountMinor > 0 && rateBasisPoints >= 0 && months > 0) { "Not a loan" }
        // More than the debt and its first interest is never needed.
        var tooSmall = 0L
        var enough = amountMinor + interestMinor(amountMinor, rateBasisPoints)
        while (enough - tooSmall > 1) {
            val payment = tooSmall + (enough - tooSmall) / 2
            if (repays(payment, amountMinor, rateBasisPoints, months)) enough = payment else tooSmall = payment
        }
        return enough
    }

    /** Every payment. The days are counted from [startedOn], never from the last one: the 31st becomes the 28th, and the 31st again. */
    public fun payments(
        amountMinor: Long,
        rateBasisPoints: Int,
        months: Int,
        startedOn: LocalDate,
    ): List<ScheduledPayment> {
        val payment = paymentMinor(amountMinor, rateBasisPoints, months)
        var owed = amountMinor
        return (1..months).map { number ->
            val interest = interestMinor(owed, rateBasisPoints)
            val amount = if (number == months) owed + interest else minOf(payment, owed + interest)
            owed = owed + interest - amount
            ScheduledPayment(number, startedOn.plus(number, DateTimeUnit.MONTH), amount, interest)
        }
    }

    private fun repays(paymentMinor: Long, amountMinor: Long, rateBasisPoints: Int, months: Int): Boolean {
        var owed = amountMinor
        repeat(months) {
            val interest = interestMinor(owed, rateBasisPoints)
            // It would only grow.
            if (paymentMinor <= interest) return false
            owed = maxOf(0, owed + interest - paymentMinor)
        }
        return owed == 0L
    }

    /** For one month, every month being a twelfth of the year. */
    private fun interestMinor(owedMinor: Long, rateBasisPoints: Int): Long =
        (owedMinor * rateBasisPoints + SHARE_OF_A_MONTH / 2) / SHARE_OF_A_MONTH

    private const val SHARE_OF_A_MONTH = 10_000L * 12
}

/**
 * @property number from 1.
 * @property interestMinor how much of [amountMinor] is the interest of this month; the rest pays the loan back.
 */
public data class ScheduledPayment(
    val number: Int,
    val dueOn: LocalDate,
    val amountMinor: Long,
    val interestMinor: Long,
)
