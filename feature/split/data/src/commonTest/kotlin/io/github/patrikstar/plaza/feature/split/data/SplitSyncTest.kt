package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.contract.RemovedShares
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** What I do gets to the server, and what the others do gets here (ADR-053). */
class SplitSyncTest {

    private val database = inMemoryDatabase()
    private val dao = database.splitDao()
    private val server = FakeSplitServer()
    private val currentUser = FakeCurrentUser()
    private val sync = SplitSync(dao, database.transactions(), server, currentUser)
    private val repository = RoomGroupRepository(dao, database.transactions(), sync, { Uuid.random().toString() })

    @AfterTest
    fun close() = database.close()

    private suspend fun sync() = sync.sync(FakeSplitServer.ME)

    private suspend fun details(id: GroupId): GroupDetails = checkNotNull(repository.observeGroupDetails(id).first())

    private suspend fun titles(id: GroupId) = details(id).expenses.map { it.title }

    private suspend fun outboxSize() = dao.observeOutboxSize().first()

    private fun GroupDetails.taxi(title: String = "Taxi", bankPaymentId: String? = null): ExpenseDraft {
        val everybody = activeMembers.map { it.id }
        val amount = Money(30_00, group.currency)
        return ExpenseDraft(title, amount, everybody.first(), Split.Equal(everybody), bankPaymentId)
    }

    private suspend fun createGroup(): GroupId =
        repository.createGroup(NewGroup("Hiking", Currency.EUR, listOf("Olena", "Taras"))).getOrThrow()

    /** On the server and here. */
    private suspend fun receiveTrip(): GroupId {
        server.addGroup(TRIP.value)
        server.putExpense(TRIP.value, "hotel", "Hotel")
        sync().getOrThrow()
        return TRIP
    }

    @Test
    fun aPullBringsWhatIsNewAndSaysWhenItCannot() = runTest {
        server.addGroup(TRIP.value)
        server.error = offline
        assertEquals(Outcome.Failure(offline), repository.refresh())

        server.error = null
        assertEquals(Outcome.Success(Unit), repository.refresh())

        assertEquals(TRIP, repository.observeGroups().first().single().id)
    }

    @Test
    fun whatWasDoneOfflineIsSentInOrder() = runTest {
        server.error = offline
        val id = createGroup()
        val before = details(id)
        val (_, olena, taras) = before.members.map { it.id }
        repository.addExpense(id, before.taxi()).getOrThrow()
        repository.settleUp(id, olena, before.members.first().id, Money(5_00, Currency.EUR)).getOrThrow()
        repository.removeMember(id, taras, MemberRemoval.RedistributeShares).getOrThrow()
        assertIs<Outcome.Failure>(sync())
        val offlineDetails = details(id)
        assertTrue(offlineDetails.expenses.single().isUnsent && offlineDetails.settlements.single().isUnsent)
        assertTrue(repository.observeGroups().first().single().hasUnsentChanges)

        server.error = null
        sync().getOrThrow()

        assertEquals(
            listOf("Group", "Member", "Member", "Expense", "Settlement", "RemovedMember"),
            server.received.map { it::class.simpleName },
        )
        assertEquals(RemovedShares.REDISTRIBUTE, (server.received.last() as OutgoingChange.RemovedMember).shares)
        assertEquals(0, outboxSize())
        val sent = details(id)
        assertFalse(sent.expenses.single().isUnsent || sent.settlements.single().isUnsent)
        assertEquals(before.members.map { it.id }, sent.members.map { it.id })
        assertEquals(offlineDetails.group.myBalance, sent.group.myBalance)
    }

    @Test
    fun aLostAnswerIsAskedForAgainWithTheSameChange() = runTest {
        val id = receiveTrip()
        repository.addExpense(id, details(id).taxi()).getOrThrow()
        server.losesAnswers = true
        assertIs<Outcome.Failure>(sync())

        server.losesAnswers = false
        sync().getOrThrow()

        val (first, second) = server.received.filterIsInstance<OutgoingChange.Expense>()
        assertEquals(first, second)
        assertEquals(listOf("Taxi", "Hotel"), titles(id))
    }

    @Test
    fun anExpenseChangedManyTimesIsSentOnceAsItIsNow() = runTest {
        val id = receiveTrip()
        val hotel = ExpenseId("hotel")
        repository.updateExpense(id, hotel, details(id).taxi("Hostel")).getOrThrow()
        repository.updateExpense(id, hotel, details(id).taxi("Camping")).getOrThrow()

        sync().getOrThrow()

        assertEquals("Camping", (server.received.single() as OutgoingChange.Expense).request.title)
    }

    @Test
    fun anotherChangeHasAnotherId() = runTest {
        val id = receiveTrip()
        repeat(2) {
            repository.updateExpense(id, ExpenseId("hotel"), details(id).taxi("Hostel $it")).getOrThrow()
            sync().getOrThrow()
        }

        val (first, second) = server.received.map { (it as OutgoingChange.Expense).request.changeId }
        assertNotEquals(first, second)
    }

    @Test
    fun aDeletedExpenseIsDeletedThere() = runTest {
        val id = receiveTrip()

        repository.deleteExpense(id, ExpenseId("hotel")).getOrThrow()
        sync().getOrThrow()

        assertEquals(listOf<OutgoingChange>(OutgoingChange.DeletedExpense(id.value, "hotel")), server.received)
        assertEquals(emptyList(), titles(id))
    }

    @Test
    fun aDeletedPaymentIsDeletedThere() = runTest {
        val id = receiveTrip()
        val (me, olena) = details(id).members.map { it.id }
        repeat(2) { repository.settleUp(id, me, olena, Money(5_00, Currency.EUR)).getOrThrow() }
        sync().getOrThrow()

        repository.deleteSettlement(id, details(id).settlements.first().id).getOrThrow()
        sync().getOrThrow()

        assertIs<OutgoingChange.DeletedSettlement>(server.received.last())
        assertEquals(1, details(id).settlements.size)
        assertEquals(listOf(true, false), server.groups.getValue(id.value).settlements.values.map { it.second != null })
    }

    @Test
    fun aPaymentOfTheBankStays() = runTest {
        val id = receiveTrip()
        val (me, olena) = details(id).members.map { it.id }
        val payment = SettlementId("payment")
        repository.settleUp(payment, id, me, olena, Money(5_00, Currency.EUR)).getOrThrow()

        assertIs<Outcome.Failure>(repository.deleteSettlement(id, payment))

        assertTrue(details(id).settlements.single().isBankPayment)
    }

    @Test
    fun anExpenseSaysThatIChangedItOnlyIfItIsDifferentNow() = runTest {
        val id = receiveTrip()
        repository.addExpense(id, details(id).taxi()).getOrThrow()
        val taxi = details(id).expenses.first()
        repository.updateExpense(id, taxi.id, details(id).taxi()).getOrThrow()
        assertNull(details(id).expenses.first().changedBy)
        assertEquals(1, outboxSize())

        repository.updateExpense(id, taxi.id, details(id).taxi("Bus")).getOrThrow()

        assertEquals(details(id).members.first { it.isMe }.id, details(id).expenses.first().changedBy)
    }

    @Test
    fun onlyTheOwnerRemovesOthers() = runTest {
        val id = receiveTrip()
        val (me, olena) = details(id).members

        assertEquals(listOf(false, true), listOf(me, olena).map { it.isOwner })
        assertIs<Outcome.Failure>(repository.removeMember(id, olena.id, MemberRemoval.KeepShares))
        assertEquals(0, outboxSize())
    }

    @Test
    fun onlyWhatIsNewIsAskedFor() = runTest {
        val id = receiveTrip()
        val seen = server.groups.getValue(id.value).version
        server.askedAfter.clear()
        sync().getOrThrow()
        assertEquals(emptyList(), server.askedAfter)

        server.putExpense(id.value, "museum", "Museum")
        server.putExpense(id.value, "hotel", "Better hotel")
        sync().getOrThrow()
        assertEquals(listOf(seen), server.askedAfter)
        assertEquals(listOf("Museum", "Better hotel"), titles(id))

        server.deleteExpense(id.value, "museum")
        sync().getOrThrow()
        assertEquals(listOf("Better hotel"), titles(id))
    }

    @Test
    fun aLongGroupComesInPages() = runTest {
        server.pageSize = 2
        server.addGroup(TRIP.value)
        (1..5).forEach { server.putExpense(TRIP.value, "e$it", "Expense $it") }

        sync().getOrThrow()

        assertEquals((5 downTo 1).map { "Expense $it" }, titles(TRIP))
        assertEquals(3, server.askedAfter.size)
    }

    /** The answer on its way doesn't have my change yet, so it must not replace it. */
    @Test
    fun aChangeMadeWhileTheAnswerIsOnItsWayIsKept() = runTest {
        val id = receiveTrip()
        server.putExpense(id.value, "museum", "Museum")
        server.onChanges = {
            server.onChanges = {}
            repository.updateExpense(id, ExpenseId("hotel"), details(id).taxi("Hostel")).getOrThrow()
        }

        sync().getOrThrow()
        assertEquals(listOf("Hostel"), titles(id))

        sync().getOrThrow()
        assertEquals(listOf("Museum", "Hostel"), titles(id))
    }

    @Test
    fun aRefusedChangeGivesWayToWhatTheServerHas() = runTest {
        val id = receiveTrip()
        repository.updateExpense(id, ExpenseId("hotel"), details(id).taxi("Hostel")).getOrThrow()
        server.errorFor = { AppError(CommonErrorCodes.UNKNOWN) }

        sync().getOrThrow()

        assertEquals(listOf("Hotel"), titles(id))
        assertEquals(0, outboxSize())
        assertEquals(LostChanges(id, "Trip", isGroupGone = false), repository.observeLostChanges().first())
        repository.forgetLostChanges()
        assertNull(repository.observeLostChanges().first())
    }

    @Test
    fun aGroupIAmNotInAnyMoreGoesAway() = runTest {
        val id = receiveTrip()
        server.groups.clear()

        sync().getOrThrow()

        assertEquals(emptyList(), repository.observeGroups().first())
        assertNull(repository.observeGroupDetails(id).first())
        assertNull(repository.observeLostChanges().first(), "Nothing of mine was lost")
    }

    @Test
    fun changesInAGroupThatIsGoneAreReported() = runTest {
        val id = receiveTrip()
        repository.addExpense(id, details(id).taxi()).getOrThrow()
        server.groups.clear()

        sync().getOrThrow()

        assertEquals(emptyList(), repository.observeGroups().first())
        assertEquals(LostChanges(id, "Trip", isGroupGone = true), repository.observeLostChanges().first())
    }

    /** One that was restored from a backup. */
    @Test
    fun aServerThatIsBehindReplacesTheGroup() = runTest {
        val id = receiveTrip()
        server.putExpense(id.value, "museum", "Museum")
        sync().getOrThrow()

        server.groups.clear()
        server.addGroup(id.value)
        sync().getOrThrow()

        assertEquals(emptyList(), titles(id))
    }

    @Test
    fun aBankPaymentCanMoveToAnotherExpense() = runTest {
        server.addGroup(TRIP.value)
        server.putExpense(TRIP.value, "old", "Old", bankPaymentId = "payment")
        sync().getOrThrow()

        server.putExpense(TRIP.value, "old", "Old")
        server.putExpense(TRIP.value, "new", "New", bankPaymentId = "payment")
        sync().getOrThrow()

        assertEquals(listOf("payment", null), details(TRIP).expenses.map { it.bankPaymentId })
    }

    @Test
    fun groupsAreInTheServersOrderWithNewOnesOnTop() = runTest {
        listOf("first", "second").forEach { server.addGroup(it) }
        sync().getOrThrow()
        val id = createGroup()

        assertEquals(listOf(id.value, "second", "first"), repository.observeGroups().first().map { it.id.value })
        sync().getOrThrow()
        assertEquals(listOf(id.value, "second", "first"), repository.observeGroups().first().map { it.id.value })
    }

    @Test
    fun aDebtPaidThroughTheBankIsSentAsOne() = runTest {
        val id = receiveTrip()
        val olena = MemberId("${id.value}-olena")

        // Sent before the update, when I was "me" in every group.
        repository.settleUp(SettlementId("payment"), id, MemberId("me"), olena, Money(5_00, Currency.EUR)).getOrThrow()
        sync().getOrThrow()

        val sent = server.received.single() as OutgoingChange.Settlement
        assertEquals("payment", sent.id)
        assertTrue(sent.request.isBankPayment)
        assertEquals("${id.value}-me", sent.request.from)
    }

    @Test
    fun nothingIsWrittenAfterASignOut() = runTest {
        server.addGroup(TRIP.value)
        server.onChanges = { currentUser.id.value = null }

        sync()

        assertNull(dao.group(TRIP.value))
    }

    private companion object {
        val TRIP = GroupId("trip")
    }
}
