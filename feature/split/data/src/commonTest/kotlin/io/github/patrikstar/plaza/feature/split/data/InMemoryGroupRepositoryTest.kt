package io.github.patrikstar.plaza.feature.split.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

class InMemoryGroupRepositoryTest {

    @Test
    fun concurrentWritesAllLandWithUniqueIds() = runTest {
        val repository = InMemoryGroupRepository()
        val groupId = GroupId("lviv")
        val before = repository.observeGroupDetails(groupId).first()!!.members.size

        // Real threads, not the test dispatcher: the compare-and-set must survive actual contention.
        withContext(Dispatchers.Default) {
            (1..WRITERS).map { async { repository.addMember(groupId, "Friend $it") } }.awaitAll()
        }

        val members = repository.observeGroupDetails(groupId).first()!!.members
        assertEquals(before + WRITERS, members.size)
        assertEquals(members.size, members.map { it.id }.toSet().size)
    }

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

        repository.addExpense(
            lviv,
            ExpenseDraft("Taxi", Money(300_00, Currency.UAH), MemberId("me"), Split.Equal(everyone)),
        )

        repository.observeGroupDetails(lviv).test {
            val details = awaitItem()!!
            assertEquals("Taxi", details.expenses.first().title)
            assertEquals(4, details.expenses.size)
            assertEquals("expense-1", details.expenses.first().id.value)
            // +230,00, then +300,00 paid − 75,00 my share.
            assertEquals(Money(455_00, Currency.UAH), details.group.myBalance)
        }
        repository.observeGroups().test {
            assertEquals(Money(455_00, Currency.UAH), awaitItem().first { it.id == lviv }.myBalance)
        }
    }

    @Test
    fun remainderOfAnExpensePaidByOtherIsMine() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")

        // Anna pays 0,05 EUR for both: shares 0,03 (me: the remainder is mine, ADR-019) + 0,02 (Anna).
        repository.addExpense(
            berlin,
            ExpenseDraft(
                "Gum",
                Money(5, Currency.EUR),
                MemberId("anna"),
                Split.Equal(listOf(MemberId("me"), MemberId("anna"))),
            ),
        )

        repository.observeGroupDetails(berlin).test {
            assertEquals(Money(42_47, Currency.EUR), awaitItem()!!.group.myBalance)
        }
    }

    @Test
    fun otherGroupsAreUntouched() = runTest {
        val repository = InMemoryGroupRepository()

        repository.addExpense(
            GroupId("lviv"),
            ExpenseDraft("Taxi", Money(300_00, Currency.UAH), MemberId("me"), Split.Equal(listOf(MemberId("me")))),
        )

        repository.observeGroups().test {
            assertEquals(
                SampleGroups.all.filter { it.id != GroupId("lviv") },
                awaitItem().filter { it.id != GroupId("lviv") },
            )
        }
    }

    @Test
    fun addingToUnknownGroupFailsWithNotFound() = runTest {
        val repository = InMemoryGroupRepository()
        val taxi =
            ExpenseDraft("Taxi", Money(300_00, Currency.UAH), MemberId("me"), Split.Equal(listOf(MemberId("me"))))

        val failure = assertIs<Outcome.Failure>(repository.addExpense(GroupId("missing"), taxi))
        assertEquals(CommonErrorCodes.NOT_FOUND, failure.error.code)
    }

    @Test
    fun addingWithStrangersOrAnotherCurrencyFails() = runTest {
        val repository = InMemoryGroupRepository()
        val taxi =
            ExpenseDraft("Taxi", Money(300_00, Currency.UAH), MemberId("me"), Split.Equal(listOf(MemberId("me"))))

        val failures = listOf(
            repository.addExpense(GroupId("lviv"), taxi.copy(split = Split.Equal(listOf(MemberId("stranger"))))),
            repository.addExpense(GroupId("berlin"), taxi),
        )

        failures.forEach { outcome ->
            val failure = assertIs<Outcome.Failure>(outcome)
            assertEquals(CommonErrorCodes.UNKNOWN, failure.error.code)
            assertIs<IllegalArgumentException>(failure.error.cause)
        }
    }

    @Test
    fun createdGroupComesFirstWithMeAndTheOthers() = runTest {
        val repository = InMemoryGroupRepository()

        val id = assertIs<Outcome.Success<GroupId>>(
            repository.createGroup(NewGroup(" Hiking ", Currency.EUR, listOf("Olena", "Taras"))),
        ).value

        repository.observeGroups().test {
            val created = awaitItem().first()
            assertEquals(id, created.id)
            assertEquals("Hiking", created.name)
            assertEquals(Money.zero(Currency.EUR), created.myBalance)
            assertEquals(3, created.memberCount)
        }
        repository.observeGroupDetails(id).test {
            val details = awaitItem()!!
            assertEquals(listOf("Dmytro", "Olena", "Taras"), details.members.map { it.name })
            assertEquals(listOf(true, false, false), details.members.map { it.isMe })
        }
    }

    @Test
    fun idsStayUniqueAcrossGroups() = runTest {
        val repository = InMemoryGroupRepository()

        val first = (repository.createGroup(NewGroup("A", Currency.UAH, listOf("Olena"))) as Outcome.Success).value
        val second = (repository.createGroup(NewGroup("B", Currency.UAH, listOf("Olena"))) as Outcome.Success).value

        assertNotEquals(first, second)
        val olenaInFirst = repository.observeGroupDetails(first).first()!!.members.last().id
        val olenaInSecond = repository.observeGroupDetails(second).first()!!.members.last().id
        assertNotEquals(olenaInFirst, olenaInSecond)
    }

    @Test
    fun addedMemberJoinsTheGroup() = runTest {
        val repository = InMemoryGroupRepository()

        repository.addMember(GroupId("berlin"), " Kyrylo ")

        val details = repository.observeGroupDetails(GroupId("berlin")).first()!!
        assertEquals(3, details.group.memberCount)
        assertEquals("Kyrylo", details.members.last().name)
        assertFalse(details.members.last().isMe)
    }

    @Test
    fun removedMemberStaysInHistoryButLeavesTheGroup() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")

        assertIs<Outcome.Success<Unit>>(repository.removeMember(berlin, MemberId("anna"), MemberRemoval.KeepShares))

        val details = repository.observeGroupDetails(berlin).first()!!
        assertEquals(1, details.group.memberCount)
        assertTrue(details.member(MemberId("anna")).isRemoved)
        assertEquals(1, details.expenses.size)
        assertEquals(Money(42_50, Currency.EUR), details.group.myBalance)
    }

    @Test
    fun removedMemberCannotTakePartInExpenseDrafts() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        repository.removeMember(berlin, MemberId("anna"), MemberRemoval.KeepShares)

        val outcome = repository.addExpense(
            berlin,
            ExpenseDraft(
                "Taxi",
                Money(10_00, Currency.EUR),
                MemberId("me"),
                Split.Equal(listOf(MemberId("me"), MemberId("anna"))),
            ),
        )

        assertIs<Outcome.Failure>(outcome)
    }

    @Test
    fun redistributedSharesGoToTheOtherParticipants() = runTest {
        val repository = InMemoryGroupRepository()
        val lviv = GroupId("lviv")

        repository.removeMember(lviv, MemberId("andrii"), MemberRemoval.RedistributeShares)

        val details = repository.observeGroupDetails(lviv).first()!!
        assertTrue(details.expenses.none { MemberId("andrii") in it.participants })
        // Was +230,00 with 4 sharing 5 480,00; now 3 share it and I take both remainders: +1 600,00 − 1 826,68.
        assertEquals(Money(-226_68, Currency.UAH), details.group.myBalance)
    }

    @Test
    fun soleParticipantKeepsTheirExpense() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        repository.addExpense(
            berlin,
            ExpenseDraft("Gift", Money(10_00, Currency.EUR), MemberId("me"), Split.Equal(listOf(MemberId("anna")))),
        )

        repository.removeMember(berlin, MemberId("anna"), MemberRemoval.RedistributeShares)

        val gift = repository.observeGroupDetails(berlin).first()!!.expenses.first()
        assertEquals(listOf(MemberId("anna")), gift.participants)
    }

    @Test
    fun meCannotBeRemoved() = runTest {
        val repository = InMemoryGroupRepository()

        val failure =
            assertIs<Outcome.Failure>(
                repository.removeMember(GroupId("berlin"), MemberId("me"), MemberRemoval.KeepShares),
            )

        assertEquals(SplitErrorCodes.MEMBER_IS_ME, failure.error.code)
    }

    @Test
    fun updatedExpenseKeepsItsIdAndPlaceAndUpdatesBalance() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        val dinner = SampleGroups.details.first { it.group.id == berlin }.expenses.single()

        repository.updateExpense(
            berlin,
            dinner.id,
            ExpenseDraft("Dinner", Money(100_00, Currency.EUR), MemberId("me"), Split.Equal(dinner.participants)),
        )

        val details = repository.observeGroupDetails(berlin).first()!!
        assertEquals(listOf(dinner.id), details.expenses.map { it.id })
        assertEquals(Money(100_00, Currency.EUR), details.expenses.single().amount)
        assertEquals(Money(50_00, Currency.EUR), details.group.myBalance)
    }

    @Test
    fun editingAnOldExpenseKeepsItsRemovedMember() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        val dinner = SampleGroups.details.first { it.group.id == berlin }.expenses.single()
        repository.removeMember(berlin, MemberId("anna"), MemberRemoval.KeepShares)

        val outcome = repository.updateExpense(
            berlin,
            dinner.id,
            ExpenseDraft("Dinner", dinner.amount, MemberId("me"), Split.Equal(dinner.participants)),
        )

        assertIs<Outcome.Success<Unit>>(outcome)
    }

    @Test
    fun updatingAMissingExpenseFailsWithNotFound() = runTest {
        val repository = InMemoryGroupRepository()
        val draft = ExpenseDraft("Taxi", Money(1_00, Currency.EUR), MemberId("me"), Split.Equal(listOf(MemberId("me"))))

        val failure = assertIs<Outcome.Failure>(repository.updateExpense(GroupId("berlin"), ExpenseId("gone"), draft))

        assertEquals(CommonErrorCodes.NOT_FOUND, failure.error.code)
    }

    @Test
    fun deletedExpenseLeavesTheBalance() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        val dinner = SampleGroups.details.first { it.group.id == berlin }.expenses.single()

        repository.deleteExpense(berlin, dinner.id)
        assertIs<Outcome.Success<Unit>>(repository.deleteExpense(berlin, dinner.id))

        val details = repository.observeGroupDetails(berlin).first()!!
        assertTrue(details.expenses.isEmpty())
        assertEquals(Money.zero(Currency.EUR), details.group.myBalance)
    }

    @Test
    fun settlingTheSuggestedTransfersSettlesTheGroup() = runTest {
        val repository = InMemoryGroupRepository()
        val lviv = GroupId("lviv")
        val transfers = repository.observeGroupDetails(lviv).first()!!.suggestedTransfers()

        transfers.forEach { assertIs<Outcome.Success<Unit>>(repository.settleUp(lviv, it.from, it.to, it.amount)) }

        val details = repository.observeGroupDetails(lviv).first()!!
        assertEquals(transfers.size, details.settlements.size)
        assertEquals(transfers.last().from, details.settlements.first().from, "newest first")
        assertTrue(details.balances().values.all { it.isZero })
        assertTrue(details.suggestedTransfers().isEmpty())
        assertEquals(Money.zero(Currency.UAH), repository.observeGroups().first().first { it.id == lviv }.myBalance)
    }

    @Test
    fun removedMemberCanStillSettle() = runTest {
        val repository = InMemoryGroupRepository()
        val berlin = GroupId("berlin")
        repository.removeMember(berlin, MemberId("anna"), MemberRemoval.KeepShares)

        val outcome = repository.settleUp(berlin, MemberId("anna"), MemberId("me"), Money(1_00, Currency.EUR))

        assertIs<Outcome.Success<Unit>>(outcome)
    }

    @Test
    fun settlingWithAnUnknownMemberFailsWithNotFound() = runTest {
        val outcome = InMemoryGroupRepository()
            .settleUp(GroupId("berlin"), MemberId("ghost"), MemberId("me"), Money(1_00, Currency.EUR))

        assertEquals(CommonErrorCodes.NOT_FOUND, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun settlementInAnotherCurrencyFails() = runTest {
        val outcome = InMemoryGroupRepository()
            .settleUp(GroupId("berlin"), MemberId("anna"), MemberId("me"), Money(1_00, Currency.UAH))

        assertIs<Outcome.Failure>(outcome)
    }

    private companion object {
        const val WRITERS = 200
    }
}
