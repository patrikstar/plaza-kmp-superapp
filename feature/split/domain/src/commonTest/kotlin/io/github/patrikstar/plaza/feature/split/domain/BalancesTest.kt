package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BalancesTest {

    private val me = MemberId("me")
    private val olena = MemberId("olena")
    private val taras = MemberId("taras")
    private val andrii = MemberId("andrii")

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private val members = listOf(
        Member(me, "Dmytro", isMe = true),
        Member(olena, "Olena", isMe = false),
        Member(taras, "Taras", isMe = false),
        Member(andrii, "Andrii", isMe = false, isRemoved = true),
    )

    @Test
    fun balancesAreWhatEachPaidMinusTheirShares() {
        val expenses = listOf(
            Expense(ExpenseId("1"), "Hotel", uah(300_00), me, Split.Equal(listOf(me, olena, taras))),
            Expense(ExpenseId("2"), "Taxi", uah(90_00), andrii, Split.Shares(mapOf(olena to 2, andrii to 1))),
        )

        val balances = balances(members, expenses, Currency.UAH)

        assertEquals(
            mapOf(me to uah(200_00), olena to uah(-160_00), taras to uah(-100_00), andrii to uah(60_00)),
            balances,
        )
        assertEquals(listOf(me, olena, taras, andrii), balances.keys.toList())
        assertEquals(0L, balances.values.sumOf { it.amountMinor })
        assertEquals(uah(200_00), myBalance(members, expenses, Currency.UAH))
    }

    @Test
    fun settledGroupNeedsNoTransfers() {
        assertTrue(simplifyDebts(mapOf(me to uah(0), olena to uah(0))).isEmpty())
        assertTrue(simplifyDebts(emptyMap()).isEmpty())
    }

    @Test
    fun largestDebtorPaysLargestCreditorFirst() {
        val transfers = simplifyDebts(
            mapOf(me to uah(200_00), olena to uah(-160_00), taras to uah(-100_00), andrii to uah(60_00)),
        )

        assertEquals(
            listOf(
                Transfer(olena, me, uah(160_00)),
                // Now Andrii (60,00) is owed more than me (40,00).
                Transfer(taras, andrii, uah(60_00)),
                Transfer(taras, me, uah(40_00)),
            ),
            transfers,
        )
    }

    @Test
    fun tiesGoToTheEarlierMember() {
        val transfers = simplifyDebts(mapOf(me to uah(10), olena to uah(10), taras to uah(-10), andrii to uah(-10)))

        assertEquals(listOf(Transfer(taras, me, uah(10)), Transfer(andrii, olena, uah(10))), transfers)
    }

    @Test
    fun planSettlesEveryoneInAtMostNMinusOneTransfers() {
        val balances = mapOf(
            me to uah(1_23),
            olena to uah(-7_77),
            taras to uah(5_00),
            andrii to uah(1_54),
        )

        val transfers = simplifyDebts(balances)

        assertTrue(transfers.size <= balances.size - 1)
        val after = balances.mapValuesTo(LinkedHashMap()) { it.value }
        transfers.forEach { transfer ->
            after[transfer.from] = after.getValue(transfer.from) + transfer.amount
            after[transfer.to] = after.getValue(transfer.to) - transfer.amount
        }
        assertTrue(after.values.all { it.isZero })
    }

    @Test
    fun balancesThatDoNotAddUpAreRejected() {
        assertFailsWith<IllegalArgumentException> { simplifyDebts(mapOf(me to uah(1), olena to uah(0))) }
    }

    @Test
    fun settlementMovesBothBalancesTowardsZero() {
        val expenses = listOf(Expense(ExpenseId("1"), "Hotel", uah(300_00), me, Split.Equal(listOf(me, olena, taras))))
        val settlements = listOf(
            Settlement(SettlementId("s1"), olena, me, uah(100_00)),
            // Overpaying flips the balance: Taras is now owed.
            Settlement(SettlementId("s2"), taras, me, uah(150_00)),
        )

        val balances = balances(members, expenses, Currency.UAH, settlements)

        assertEquals(
            mapOf(me to uah(-50_00), olena to uah(0), taras to uah(50_00), andrii to uah(0)),
            balances,
        )
        assertEquals(uah(-50_00), myBalance(members, expenses, Currency.UAH, settlements))
    }

    @Test
    fun settlementMovesAPositiveAmountBetweenTwoMembers() {
        assertFailsWith<IllegalArgumentException> { Settlement(SettlementId("s"), olena, me, uah(0)) }
        assertFailsWith<IllegalArgumentException> { Settlement(SettlementId("s"), me, me, uah(1)) }
    }
}
