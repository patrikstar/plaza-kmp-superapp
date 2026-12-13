package io.github.patrikstar.plaza.feature.split.data

import kotlin.test.Test
import kotlin.test.assertEquals

class SampleGroupsTest {

    @Test
    fun sampleBalancesMatchEqualSplit() {
        SampleGroups.details.forEach { details ->
            val me = details.members.single { it.isMe }
            val totalMinor = details.expenses.sumOf { it.amount.amountMinor }
            val paidByMeMinor = details.expenses.filter { it.paidBy == me.id }.sumOf { it.amount.amountMinor }
            val shareMinor = totalMinor / details.members.size

            assertEquals(0L, totalMinor % details.members.size, "${details.group.id}: total must split evenly")
            assertEquals(
                expected = paidByMeMinor - shareMinor,
                actual = details.group.myBalance.amountMinor,
                message = "${details.group.id}: balance",
            )
        }
    }
}
