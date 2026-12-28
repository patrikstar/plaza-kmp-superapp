package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AllocationTest {

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    @Test
    fun equalWeightsGiveTheRemainderToOnePart() {
        assertEquals(listOf(uah(33_34), uah(33_33), uah(33_33)), uah(100_00).allocate(listOf(1, 1, 1), remainderTo = 0))
        assertEquals(listOf(uah(33_33), uah(33_33), uah(33_34)), uah(100_00).allocate(listOf(1, 1, 1), remainderTo = 2))
    }

    @Test
    fun theWholeRemainderGoesToOnePart() {
        // 1,01 among 3: 33 each, 2 kopiyky left, both to the chosen part.
        assertEquals(listOf(uah(33), uah(35), uah(33)), uah(1_01).allocate(listOf(1, 1, 1), remainderTo = 1))
    }

    @Test
    fun weightsAreProportional() {
        assertEquals(listOf(uah(25_00), uah(75_00)), uah(100_00).allocate(listOf(1, 3), remainderTo = 0))
        // Percent in basis points: 33,33 % + 66,67 % of 10,00.
        assertEquals(listOf(uah(3_34), uah(6_66)), uah(10_00).allocate(listOf(3_333, 6_667), remainderTo = 0))
    }

    @Test
    fun zeroWeightGetsNothing() {
        assertEquals(listOf(uah(10_00), uah(0)), uah(10_00).allocate(listOf(1, 0), remainderTo = 0))
    }

    @Test
    fun partsAlwaysAddUpToTheAmount() {
        val weightSets =
            listOf(listOf(1L, 1L, 1L), listOf(2L, 3L, 7L), listOf(3_333L, 3_333L, 3_334L), listOf(1L, 999L))
        weightSets.forEach { weights ->
            (0L..2_000L).forEach { minor ->
                val parts = uah(minor).allocate(weights, remainderTo = 0)
                assertEquals(minor, parts.sumOf { it.amountMinor }, "$minor by $weights")
            }
        }
    }

    @Test
    fun hugeAmountsDoNotOverflow() {
        val huge = uah(Long.MAX_VALUE)
        val parts = huge.allocate(listOf(MAX_TOTAL_WEIGHT - 1, 1), remainderTo = 0)
        assertEquals(Long.MAX_VALUE, parts[0].amountMinor + parts[1].amountMinor)
    }

    @Test
    fun theRemainderIsThePayersOrTheFirstOnes() {
        assertEquals(1, remainderIndex(listOf("olena", "taras"), payer = "taras"))
        assertEquals(0, remainderIndex(listOf("olena", "taras"), payer = "marta"))
        assertFailsWith<IllegalArgumentException> { remainderIndex(emptyList(), payer = "marta") }
    }

    @Test
    fun aRemovedPartGoesToTheOthersInProportion() {
        // 20 % + 30 % + 50 %: the 30 % go 2 : 5 to the others.
        assertEquals(listOf(28_58L, 71_42L), redistribute(listOf(20_00, 30_00, 50_00), removed = 1, remainderTo = 0))
        assertEquals(listOf(28_57L, 71_43L), redistribute(listOf(20_00, 30_00, 50_00), removed = 1, remainderTo = 1))
    }

    @Test
    fun rejectsInvalidInput() {
        assertFailsWith<IllegalArgumentException> { uah(-1).allocate(listOf(1), remainderTo = 0) }
        assertFailsWith<IllegalArgumentException> { uah(1).allocate(emptyList(), remainderTo = 0) }
        assertFailsWith<IllegalArgumentException> { uah(1).allocate(listOf(0, 0), remainderTo = 0) }
        assertFailsWith<IllegalArgumentException> { uah(1).allocate(listOf(1, -1), remainderTo = 0) }
        assertFailsWith<IllegalArgumentException> { uah(1).allocate(listOf(1, 0), remainderTo = 1) }
        assertFailsWith<IllegalArgumentException> { uah(1).allocate(listOf(MAX_TOTAL_WEIGHT, 1), remainderTo = 0) }
    }
}
