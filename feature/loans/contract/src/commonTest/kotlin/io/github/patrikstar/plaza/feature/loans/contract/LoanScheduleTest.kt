package io.github.patrikstar.plaza.feature.loans.contract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class LoanScheduleTest {

    @Test
    fun aYearAtTwentyFourPercent() {
        assertEquals(5_673_58, LoanSchedule.paymentMinor(60_000_00, 24_00, 12))
    }

    @Test
    fun everythingIsPaidBackAndTheLastPaymentIsNeverBigger() {
        for (amount in listOf(200_00L, 5_000_01L, 123_456_78L, 500_000_00L)) {
            for (rate in listOf(0, 9_00, 11_00, 24_00)) {
                for (months in listOf(6, 12, 24, 36)) {
                    val payments = LoanSchedule.payments(amount, rate, months, LocalDate(2027, 1, 31))
                    val payment = LoanSchedule.paymentMinor(amount, rate, months)

                    assertEquals((1..months).toList(), payments.map { it.number })
                    assertEquals(amount, payments.sumOf { it.amountMinor - it.interestMinor })
                    assertTrue(payments.dropLast(1).all { it.amountMinor == payment }, "$amount $rate $months")
                    assertTrue(payments.last().amountMinor in 1..payment, "$amount $rate $months")
                }
            }
        }
    }

    @Test
    fun theDaysAreCountedFromTheFirstOne() {
        val days = LoanSchedule.payments(60_000_00, 24_00, 6, startedOn = LocalDate(2027, 1, 31)).map { it.dueOn }

        assertEquals(listOf(LocalDate(2027, 2, 28), LocalDate(2027, 3, 31), LocalDate(2027, 4, 30)), days.take(3))
    }
}
