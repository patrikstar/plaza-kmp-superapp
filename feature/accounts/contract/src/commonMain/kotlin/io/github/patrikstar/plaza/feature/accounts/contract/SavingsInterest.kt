package io.github.patrikstar.plaza.feature.accounts.contract

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus

/**
 * What savings earn (ADR-055): interest for every day on the balance at its end, added up exactly and rounded once. One rule for
 * the server, which pays it, and the apps, which show what has been earned so far.
 */
public object SavingsInterest {
    /** The bank's day, wherever the customer is. The older name of Kyiv: old phones don't know the new one. */
    public val TIME_ZONE: TimeZone = TimeZoneContext.System.get("Europe/Kiev")

    /**
     * For the days from [from] up to [until], which isn't one of them.
     *
     * @param changes everything that has moved on the account before [until], in any order.
     * @param rateBasisPoints a year, in hundredths of a percent.
     */
    public fun earnedMinor(
        changes: List<BalanceChange>,
        rateBasisPoints: Int,
        from: LocalDate,
        until: LocalDate,
    ): Long {
        val changeByDay = changes.groupingBy { it.on }.fold(0L) { sum, change -> sum + change.amountMinor }
        var balance = changeByDay.filterKeys { it < from }.values.sum()
        var sumOfBalances = 0L
        var day = from
        while (day < until) {
            balance += changeByDay[day] ?: 0
            sumOfBalances += balance
            day = day.plus(1, DateTimeUnit.DAY)
        }
        return (sumOfBalances * rateBasisPoints + SHARE_OF_A_DAY / 2) / SHARE_OF_A_DAY
    }

    private const val BASIS_POINTS = 10_000L
    private const val DAYS_IN_A_YEAR = 365L
    private const val SHARE_OF_A_DAY = BASIS_POINTS * DAYS_IN_A_YEAR
}

/** @property amountMinor negative for money out. */
public class BalanceChange(public val on: LocalDate, public val amountMinor: Long)
