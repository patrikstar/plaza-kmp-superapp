package io.github.patrikstar.plaza.feature.split.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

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

    @Test
    fun addedExpenseComesFirstAndUpdatesBalance() = runTest {
        val repository = InMemoryGroupRepository()
        val lviv = GroupId("lviv")
        val everyone = listOf("me", "olena", "taras", "andrii").map(::MemberId)

        repository.addExpense(lviv, NewExpense("Taxi", Money(300_00, Currency.UAH), MemberId("me"), everyone))

        repository.observeGroupDetails(lviv).test {
            val details = awaitItem()!!
            assertEquals("Taxi", details.expenses.first().title)
            assertEquals(4, details.expenses.size)
            assertEquals("lviv-4", details.expenses.first().id.value)
            // +230,00, then +300,00 paid − 75,00 my share.
            assertEquals(Money(455_00, Currency.UAH), details.group.myBalance)
        }
        repository.observeGroups().test {
            assertEquals(Money(455_00, Currency.UAH), awaitItem().first { it.id == lviv }.myBalance)
        }
    }

    @Test
    fun expensePaidByOtherWithRemainderLowersMyBalanceByMyShare() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")

        // Anna pays 0,05 EUR for both: shares 0,02 (me) + 0,03 (Anna, the payer, takes the remainder).
        repository.addExpense(
            berlin,
            NewExpense("Gum", Money(5, Currency.EUR), MemberId("anna"), listOf(MemberId("me"), MemberId("anna"))),
        )

        repository.observeGroupDetails(berlin).test {
            assertEquals(Money(42_48, Currency.EUR), awaitItem()!!.group.myBalance)
        }
    }

    @Test
    fun otherGroupsAreUntouched() = runTest {
        val repository = InMemoryGroupRepository()

        repository.addExpense(
            GroupId("lviv"),
            NewExpense("Taxi", Money(300_00, Currency.UAH), MemberId("me"), listOf(MemberId("me"))),
        )

        repository.observeGroups().test {
            assertEquals(
                SampleGroups.all.filter { it.id != GroupId("lviv") },
                awaitItem().filter {
                    it.id !=
                        GroupId("lviv")
                },
            )
        }
    }

    @Test
    fun addingToUnknownGroupFailsWithNotFound() = runTest {
        val repository = InMemoryGroupRepository()
        val taxi = NewExpense("Taxi", Money(300_00, Currency.UAH), MemberId("me"), listOf(MemberId("me")))

        val failure = assertIs<Outcome.Failure>(repository.addExpense(GroupId("missing"), taxi))
        assertEquals(CommonErrorCodes.NOT_FOUND, failure.error.code)
    }

    @Test
    fun addingWithStrangersOrAnotherCurrencyFails() = runTest {
        val repository = InMemoryGroupRepository()
        val taxi = NewExpense("Taxi", Money(300_00, Currency.UAH), MemberId("me"), listOf(MemberId("me")))

        val failures = listOf(
            repository.addExpense(GroupId("lviv"), taxi.copy(participants = listOf(MemberId("stranger")))),
            repository.addExpense(GroupId("berlin"), taxi),
        )

        failures.forEach { outcome ->
            val failure = assertIs<Outcome.Failure>(outcome)
            assertEquals(CommonErrorCodes.UNKNOWN, failure.error.code)
            assertIs<IllegalArgumentException>(failure.error.cause)
        }
    }
}
