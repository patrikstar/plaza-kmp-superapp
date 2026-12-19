package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SplitTest {

    private val me = MemberId("me")
    private val olena = MemberId("olena")
    private val taras = MemberId("taras")

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    @Test
    fun equalSplitGivesTheRemainderToMe() {
        assertEquals(
            mapOf(olena to uah(33_33), me to uah(33_34), taras to uah(33_33)),
            Split.Equal(listOf(olena, me, taras)).shares(uah(100_00), payer = olena, me = me),
        )
    }

    @Test
    fun withoutMeTheRemainderGoesToThePayerThenToTheFirst() {
        assertEquals(
            mapOf(olena to uah(49), taras to uah(50)),
            Split.Equal(listOf(olena, taras)).shares(uah(99), payer = taras, me = me),
        )
        assertEquals(
            mapOf(olena to uah(50), taras to uah(49)),
            Split.Equal(listOf(olena, taras)).shares(uah(99), payer = me, me = me),
        )
    }

    @Test
    fun sharesAreProportional() {
        assertEquals(
            mapOf(me to uah(25_00), olena to uah(50_00), taras to uah(25_00)),
            Split.Shares(mapOf(me to 1, olena to 2, taras to 1)).shares(uah(100_00), payer = me, me = me),
        )
    }

    @Test
    fun percentagesAreOfTheAmount() {
        assertEquals(
            mapOf(me to uah(3_34), olena to uah(6_66)),
            Split.Percent(mapOf(me to 33_33, olena to 66_67)).shares(uah(10_00), payer = olena, me = me),
        )
    }

    @Test
    fun exactAmountsAreKept() {
        val amounts = mapOf(me to uah(70_00), olena to uah(30_00))
        assertEquals(amounts, Split.Exact(amounts).shares(uah(100_00), payer = me, me = me))
    }

    @Test
    fun everyKindAddsUpToTheAmount() {
        val splits = listOf(
            Split.Equal(listOf(me, olena, taras)),
            Split.Shares(mapOf(me to 3, olena to 5, taras to 7)),
            Split.Percent(mapOf(me to 33_33, olena to 33_33, taras to 33_34)),
        )
        splits.forEach { split ->
            (1L..1_000L).forEach { minor ->
                val total = split.shares(uah(minor), payer = taras, me = me).values.sumOf { it.amountMinor }
                assertEquals(minor, total, "$split of $minor")
            }
        }
    }

    @Test
    fun invalidSplitsAreRejected() {
        assertFailsWith<IllegalArgumentException> { Split.Equal(emptyList()) }
        assertFailsWith<IllegalArgumentException> { Split.Equal(listOf(me, me)) }
        assertFailsWith<IllegalArgumentException> { Split.Shares(mapOf(me to 0)) }
        assertFailsWith<IllegalArgumentException> { Split.Percent(mapOf(me to 50_00, olena to 49_99)) }
        assertFailsWith<IllegalArgumentException> { Split.Exact(mapOf(me to uah(0))) }
    }

    @Test
    fun exactAmountsMustAddUpToTheExpense() {
        assertFailsWith<IllegalArgumentException> {
            Expense(ExpenseId("1"), "Rent", uah(100_00), me, Split.Exact(mapOf(me to uah(60_00), olena to uah(30_00))))
        }
    }

    @Test
    fun removingAParticipantRedistributesTheirPart() {
        assertEquals(Split.Equal(listOf(me, taras)), Split.Equal(listOf(me, olena, taras)).without(olena, me))
        assertEquals(Split.Shares(mapOf(me to 1)), Split.Shares(mapOf(me to 1, olena to 2)).without(olena, me))
        // 20 % + 30 % + 50 %: Olena's 30 % goes 2 : 5 to the others, the remainder to me.
        assertEquals(
            Split.Percent(mapOf(me to 28_58, taras to 71_42)),
            Split.Percent(mapOf(me to 20_00, olena to 30_00, taras to 50_00)).without(olena, me),
        )
        assertEquals(
            Split.Exact(mapOf(me to uah(40_00), taras to uah(60_00))),
            Split.Exact(mapOf(me to uah(20_00), olena to uah(50_00), taras to uah(30_00))).without(olena, me),
        )
    }

    @Test
    fun soleParticipantStays() {
        val split = Split.Shares(mapOf(olena to 2))
        assertEquals(split, split.without(olena, me))
        assertEquals(split, split.without(taras, me))
    }

    @Test
    fun myBalanceCountsWhatIPaidMinusMyShares() {
        val members =
            listOf(Member(me, "Dmytro", isMe = true), Member(olena, "Olena", false), Member(taras, "Taras", false))
        val expenses = listOf(
            // I paid 100,00 for 3, the remainder is mine: +100,00 − 33,34.
            Expense(ExpenseId("1"), "Taxi", uah(100_00), paidBy = me, split = Split.Equal(listOf(me, olena, taras))),
            // Olena paid 60,00, I have 1 of 3 shares: −20,00.
            Expense(
                ExpenseId("2"),
                "Coffee",
                uah(60_00),
                paidBy = olena,
                split = Split.Shares(mapOf(olena to 2, me to 1)),
            ),
            // Not my expense: 0.
            Expense(ExpenseId("3"), "Gift", uah(10_00), paidBy = taras, split = Split.Equal(listOf(olena))),
        )

        assertEquals(uah(46_66), myBalance(members, expenses, Currency.UAH))
    }
}
