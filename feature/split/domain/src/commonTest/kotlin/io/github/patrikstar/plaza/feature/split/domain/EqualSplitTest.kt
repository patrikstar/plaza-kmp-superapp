package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EqualSplitTest {

    private val me = MemberId("me")
    private val olena = MemberId("olena")
    private val taras = MemberId("taras")

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    @Test
    fun evenAmountIsSplitEqually() {
        assertEquals(
            mapOf(me to uah(100_00), olena to uah(100_00), taras to uah(100_00)),
            EqualSplit.shares(uah(300_00), listOf(me, olena, taras), payer = me),
        )
    }

    @Test
    fun remainderGoesToPayer() {
        assertEquals(
            mapOf(me to uah(33_33), olena to uah(33_34), taras to uah(33_33)),
            EqualSplit.shares(uah(100_00), listOf(me, olena, taras), payer = olena),
        )
    }

    @Test
    fun remainderGoesToFirstParticipantWhenPayerDoesNotTakePart() {
        assertEquals(
            mapOf(olena to uah(50), taras to uah(49)),
            EqualSplit.shares(uah(99), listOf(olena, taras), payer = me),
        )
    }

    @Test
    fun sharesAlwaysAddUpToAmount() {
        val participants = listOf(me, olena, taras)
        (1L..1_000L).forEach { minor ->
            val total = EqualSplit.shares(uah(minor), participants, payer = taras).values.sumOf { it.amountMinor }
            assertEquals(minor, total, "amount $minor")
        }
    }

    @Test
    fun myBalanceCountsWhatIPaidMinusMyShares() {
        val members =
            listOf(Member(me, "Dmytro", isMe = true), Member(olena, "Olena", false), Member(taras, "Taras", false))
        val expenses = listOf(
            // I paid 100,00 for 3, remainder is mine: +100,00 − 33,34.
            Expense(ExpenseId("1"), "Taxi", uah(100_00), paidBy = me, participants = listOf(me, olena, taras)),
            // Olena paid 60,00 for her and me: −30,00.
            Expense(ExpenseId("2"), "Coffee", uah(60_00), paidBy = olena, participants = listOf(olena, me)),
            // Not my expense: 0.
            Expense(ExpenseId("3"), "Gift", uah(10_00), paidBy = taras, participants = listOf(olena)),
        )

        assertEquals(uah(36_66), myBalance(members, expenses, Currency.UAH))
    }

    @Test
    fun expenseNeedsParticipants() {
        assertFailsWith<IllegalArgumentException> {
            Expense(ExpenseId("1"), "Taxi", uah(1_00), paidBy = me, participants = emptyList())
        }
        assertFailsWith<IllegalArgumentException> {
            Expense(ExpenseId("1"), "Taxi", uah(1_00), paidBy = me, participants = listOf(me, me))
        }
    }
}
