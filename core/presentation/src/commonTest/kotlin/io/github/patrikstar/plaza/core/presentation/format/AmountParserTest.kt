package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals

class AmountParserTest {

    private val uah = Currency.UAH
    private val noFraction = Currency("JPY", 0)

    private fun valid(minor: Long, currency: Currency = uah) = AmountParseResult.Valid(Money(minor, currency))

    private fun invalid(error: AmountInputError) = AmountParseResult.Invalid(error)

    @Test
    fun parsesWholeNumbers() {
        assertEquals(valid(300_00), AmountParser.parse("300", uah))
        assertEquals(valid(7_00), AmountParser.parse("007", uah))
    }

    @Test
    fun acceptsCommaAndDotAsDecimalSeparator() {
        assertEquals(valid(12_50), AmountParser.parse("12,50", uah))
        assertEquals(valid(12_50), AmountParser.parse("12.50", uah))
        assertEquals(valid(12_50), AmountParser.parse("12,5", uah))
    }

    @Test
    fun acceptsIncompleteSeparators() {
        assertEquals(valid(12_00), AmountParser.parse("12.", uah))
        assertEquals(valid(50), AmountParser.parse(",5", uah))
    }

    @Test
    fun ignoresSpacesAsGroupSeparators() {
        assertEquals(valid(1_234_50), AmountParser.parse("1 234,50", uah))
        assertEquals(valid(1_234_50), AmountParser.parse("1 234,50", uah))
        assertEquals(valid(1_234_50), AmountParser.parse("1 234,50", uah))
        assertEquals(valid(1_234_50), AmountParser.parse("1 234.50", uah))
        assertEquals(valid(300_00), AmountParser.parse("  300  ", uah))
    }

    @Test
    fun usesFractionDigitsOfCurrency() {
        assertEquals(invalid(AmountInputError.TooManyFractionDigits), AmountParser.parse("1,234", uah))
        assertEquals(valid(500, noFraction), AmountParser.parse("500", noFraction))
        assertEquals(invalid(AmountInputError.TooManyFractionDigits), AmountParser.parse("500,5", noFraction))
        assertEquals(valid(500, noFraction), AmountParser.parse("500.", noFraction))
    }

    @Test
    fun rejectsEmptyInput() {
        assertEquals(invalid(AmountInputError.Required), AmountParser.parse("", uah))
        assertEquals(invalid(AmountInputError.Required), AmountParser.parse("   ", uah))
    }

    @Test
    fun rejectsZeroAndNegative() {
        assertEquals(invalid(AmountInputError.NotPositive), AmountParser.parse("0", uah))
        assertEquals(invalid(AmountInputError.NotPositive), AmountParser.parse("0,00", uah))
        assertEquals(invalid(AmountInputError.NotPositive), AmountParser.parse("-5", uah))
        assertEquals(invalid(AmountInputError.NotPositive), AmountParser.parse("−5,00", uah))
    }

    @Test
    fun rejectsGarbage() {
        listOf("abc", "12a", "1,234.50", "1..2", ",", ".", "+5", "1e3", "₴ 5", "5 UAH").forEach { input ->
            assertEquals(invalid(AmountInputError.InvalidFormat), AmountParser.parse(input, uah), "input '$input'")
        }
    }

    @Test
    fun rejectsAmountsThatOverflowLong() {
        // Long.MAX_VALUE = 9 223 372 036 854 775 807 minor units = 92 233 720 368 547 758,07 UAH.
        assertEquals(valid(Long.MAX_VALUE), AmountParser.parse("92233720368547758,07", uah))
        assertEquals(invalid(AmountInputError.TooLarge), AmountParser.parse("92233720368547758,08", uah))
        assertEquals(invalid(AmountInputError.TooLarge), AmountParser.parse("99999999999999999999999", uah))
    }

    @Test
    fun rejectsAmountsAboveTheMaximum() {
        assertEquals(valid(500), AmountParser.parse("5", uah, maxMinor = 500))
        assertEquals(invalid(AmountInputError.TooLarge), AmountParser.parse("5.01", uah, maxMinor = 500))
        assertEquals(invalid(AmountInputError.Required), AmountParser.parse("", uah, maxMinor = 500))
    }

    @Test
    fun anEmptyBoundIsAnOpenEnd() {
        val open = AmountParser.parseBound(" ", uah)
        assertEquals(null, open.money)
        assertEquals(null, open.error)
        assertEquals(Money(5_00, uah), AmountParser.parseBound("5", uah).money)
        assertEquals(AmountInputError.InvalidFormat, AmountParser.parseBound("abc", uah).error)

        val five = AmountParser.parseBound("5", uah)
        assertEquals(true, five.isAbove(AmountParser.parseBound("4", uah)))
        assertEquals(false, five.isAbove(five))
        assertEquals(false, five.isAbove(open))
    }

    @Test
    fun toInputIsTheInverseOfParse() {
        val uah = Currency.UAH
        assertEquals("1234.50", AmountParser.toInput(Money(1_234_50, uah)))
        assertEquals("5", AmountParser.toInput(Money(5_00, uah)))
        assertEquals("0.07", AmountParser.toInput(Money(7, uah)))
        assertEquals("42", AmountParser.toInput(Money(42, Currency("JPY", 0))))
        listOf(1L, 7L, 10L, 500L, 1_234_50L, 99_999_99L).forEach { minor ->
            val money = Money(minor, uah)
            assertEquals(AmountParseResult.Valid(money), AmountParser.parse(AmountParser.toInput(money), uah))
        }
    }
}
