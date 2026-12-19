package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals

class SplitInputTest {

    @Test
    fun parsesPercentagesWithEitherSeparator() {
        assertEquals(ParsedPercent.Valid(25_00), SplitInput.parseBasisPoints("25"))
        assertEquals(ParsedPercent.Valid(12_50), SplitInput.parseBasisPoints("12,5"))
        assertEquals(ParsedPercent.Valid(33_33), SplitInput.parseBasisPoints(" 33.33 % "))
        assertEquals(ParsedPercent.Valid(50), SplitInput.parseBasisPoints(".5"))
        assertEquals(ParsedPercent.Valid(100_00), SplitInput.parseBasisPoints("100"))
    }

    @Test
    fun rejectsBadPercentages() {
        assertEquals(ParsedPercent.Invalid(SplitValueError.Required), SplitInput.parseBasisPoints(" "))
        assertEquals(ParsedPercent.Invalid(SplitValueError.InvalidFormat), SplitInput.parseBasisPoints("1.234"))
        assertEquals(ParsedPercent.Invalid(SplitValueError.InvalidFormat), SplitInput.parseBasisPoints("1,2.3"))
        assertEquals(ParsedPercent.Invalid(SplitValueError.InvalidFormat), SplitInput.parseBasisPoints("-5"))
        assertEquals(ParsedPercent.Invalid(SplitValueError.OutOfRange), SplitInput.parseBasisPoints("0"))
        assertEquals(ParsedPercent.Invalid(SplitValueError.OutOfRange), SplitInput.parseBasisPoints("100.01"))
    }

    @Test
    fun formatsBasisPointsTheWayTheyAreParsed() {
        listOf(1L, 50L, 12_50L, 33_33L, 100_00L).forEach { basisPoints ->
            val text = SplitInput.formatBasisPoints(basisPoints)
            assertEquals(ParsedPercent.Valid(basisPoints.toInt()), SplitInput.parseBasisPoints(text), text)
        }
        assertEquals("12.5", SplitInput.formatBasisPoints(12_50))
    }

    @Test
    fun initialValuesAreAnEvenSplitWithTheRemainderOnMe() {
        val ids = listOf("olena", "me", "taras")
        val amount = Money(100_00, Currency.UAH)

        assertEquals(listOf("33.33", "33.34", "33.33"), SplitInput.initialValues(SplitMode.Exact, amount, ids, "me"))
        assertEquals(listOf("33.33", "33.34", "33.33"), SplitInput.initialValues(SplitMode.Percent, null, ids, "me"))
        assertEquals(listOf("1", "1", "1"), SplitInput.initialValues(SplitMode.Shares, null, ids, "me"))
        assertEquals(listOf("", "", ""), SplitInput.initialValues(SplitMode.Exact, null, ids, "me"))
    }
}
