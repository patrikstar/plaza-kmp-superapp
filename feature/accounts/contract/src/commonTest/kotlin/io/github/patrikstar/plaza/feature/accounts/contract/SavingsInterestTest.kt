package io.github.patrikstar.plaza.feature.accounts.contract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class SavingsInterestTest {

    private val november = LocalDate(2026, 11, 1)
    private val december = LocalDate(2026, 12, 1)

    @Test
    fun aWholeMonthEarnsForEachOfItsDays() {
        val changes = listOf(BalanceChange(LocalDate(2026, 10, 5), 36_500_00))
        assertEquals(300_00, SavingsInterest.earnedMinor(changes, 10_00, november, december))
    }

    @Test
    fun aDayCountsWithWhatIsLeftAtItsEnd() {
        val changes = listOf(
            BalanceChange(LocalDate(2026, 11, 29), 36_500_00),
            // Came and went on one day.
            BalanceChange(LocalDate(2026, 11, 15), 36_500_00),
            BalanceChange(LocalDate(2026, 11, 15), -36_500_00),
            BalanceChange(LocalDate(2026, 11, 30), -18_250_00),
        )
        assertEquals(15_00, SavingsInterest.earnedMinor(changes, 10_00, november, december))
    }

    @Test
    fun itIsRoundedOnceAndNotEveryDay() {
        // 0.27 of a minor unit a day: nothing, if every day were rounded.
        val changes = listOf(BalanceChange(november, 10_00))
        assertEquals(8, SavingsInterest.earnedMinor(changes, 10_00, november, december))
    }

    @Test
    fun nothingIsEarnedWithoutMoneyOrDays() {
        assertEquals(0, SavingsInterest.earnedMinor(emptyList(), 10_00, november, december))
        assertEquals(
            0,
            SavingsInterest.earnedMinor(listOf(BalanceChange(november, 10_00)), 10_00, november, november),
        )
    }
}
