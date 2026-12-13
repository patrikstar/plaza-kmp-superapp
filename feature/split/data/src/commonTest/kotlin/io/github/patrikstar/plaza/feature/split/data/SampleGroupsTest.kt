package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.domain.myBalance
import kotlin.test.Test
import kotlin.test.assertEquals

class SampleGroupsTest {

    @Test
    fun sampleBalancesMatchEqualSplit() {
        SampleGroups.details.forEach { details ->
            assertEquals(
                expected = myBalance(details.members, details.expenses, details.group.currency),
                actual = details.group.myBalance,
                message = "${details.group.id}: balance",
            )
        }
    }
}
