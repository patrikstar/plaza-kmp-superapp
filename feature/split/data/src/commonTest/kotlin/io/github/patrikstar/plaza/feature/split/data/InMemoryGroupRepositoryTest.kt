package io.github.patrikstar.plaza.feature.split.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InMemoryGroupRepositoryTest {

    @Test
    fun emitsSampleGroupsByDefault() = runTest {
        InMemoryGroupRepository().observeGroups().test {
            assertEquals(SampleGroups.all, awaitItem())
        }
    }

    @Test
    fun emitsGivenGroups() = runTest {
        val details = SampleGroups.details.take(1)

        InMemoryGroupRepository(details).observeGroups().test {
            assertEquals(details.map { it.group }, awaitItem())
        }
    }

    @Test
    fun emitsDetailsOfRequestedGroup() = runTest {
        InMemoryGroupRepository().observeGroupDetails(GroupId("lviv")).test {
            assertEquals(SampleGroups.details.first { it.group.id == GroupId("lviv") }, awaitItem())
        }
    }

    @Test
    fun emitsNullForUnknownGroup() = runTest {
        InMemoryGroupRepository().observeGroupDetails(GroupId("missing")).test {
            assertNull(awaitItem())
        }
    }

    /** Equal split of the sample expenses must give the stored balance — the demo shouldn't show impossible numbers. */
    @Test
    fun sampleBalancesMatchEqualSplitOfExpenses() {
        SampleGroups.details.forEach { details ->
            val currency = details.group.currency
            val memberCount = details.members.size
            val myBalance = details.expenses.fold(Money.zero(currency)) { balance, expense ->
                val share = Money(expense.amount.amountMinor / memberCount, currency)
                if (details.member(expense.paidBy).isMe) balance + expense.amount - share else balance - share
            }
            assertEquals(details.group.myBalance, myBalance, "Balance of ${details.group.name}")
        }
    }
}
