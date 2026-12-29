package io.github.patrikstar.plaza.feature.split.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** A fake, not a mock: real behavior (streams), controlled by the test. */
internal class FakeGroupRepository : GroupRepository {
    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    private val groups = MutableSharedFlow<List<Group>>(replay = 1)
    private val details = MutableSharedFlow<List<GroupDetails>>(replay = 1)

    /** While set, collecting `observeGroups` fails. Checked on every collection, so a retry sees the current value. */
    var observeGroupsError: Exception? = null

    override fun observeGroups(): Flow<List<Group>> = flow {
        observeGroupsError?.let { throw it }
        emitAll(groups)
    }

    /** While set, collecting `observeGroupDetails` fails. Checked on every collection, like [observeGroupsError]. */
    var observeDetailsError: Exception? = null

    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> = flow {
        observeDetailsError?.let { throw it }
        emitAll(details.map { all -> all.firstOrNull { it.group.id == id } })
    }

    /** Every `addExpense` call, in order. */
    val addedExpenses = mutableListOf<Pair<GroupId, ExpenseDraft>>()

    /** Set to make the next `addExpense` calls fail with this error's code. */
    var addExpenseError: AppError? = null

    override suspend fun addExpense(groupId: GroupId, expense: ExpenseDraft): Outcome<Unit> {
        addExpenseError?.let { return Outcome.Failure(it) }
        addedExpenses += groupId to expense
        return Outcome.Success(Unit)
    }

    val updatedExpenses = mutableListOf<Triple<GroupId, ExpenseId, ExpenseDraft>>()

    override suspend fun updateExpense(groupId: GroupId, expenseId: ExpenseId, expense: ExpenseDraft): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        updatedExpenses += Triple(groupId, expenseId, expense)
        return Outcome.Success(Unit)
    }

    val deletedExpenses = mutableListOf<Pair<GroupId, ExpenseId>>()

    override suspend fun deleteExpense(groupId: GroupId, expenseId: ExpenseId): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        deletedExpenses += groupId to expenseId
        return Outcome.Success(Unit)
    }

    /** Every `createGroup` call, in order. Created groups get the ids `new-1`, `new-2`, … */
    val createdGroups = mutableListOf<NewGroup>()

    override suspend fun createGroup(group: NewGroup): Outcome<GroupId> {
        writeError?.let { return Outcome.Failure(it) }
        createdGroups += group
        return Outcome.Success(GroupId("new-${createdGroups.size}"))
    }

    val addedMembers = mutableListOf<Pair<GroupId, String>>()

    override suspend fun addMember(groupId: GroupId, name: String): Outcome<MemberId> {
        writeError?.let { return Outcome.Failure(it) }
        addedMembers += groupId to name
        return Outcome.Success(MemberId("new-${addedMembers.size}"))
    }

    val removedMembers = mutableListOf<Triple<GroupId, MemberId, MemberRemoval>>()

    override suspend fun removeMember(groupId: GroupId, memberId: MemberId, removal: MemberRemoval): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        removedMembers += Triple(groupId, memberId, removal)
        return Outcome.Success(Unit)
    }

    data class SettleUpCall(val groupId: GroupId, val from: MemberId, val to: MemberId, val amount: Money)

    val settlements = mutableListOf<SettleUpCall>()

    override suspend fun settleUp(groupId: GroupId, from: MemberId, to: MemberId, amount: Money): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        settlements += SettleUpCall(groupId, from, to, amount)
        return Outcome.Success(Unit)
    }

    override suspend fun settleUp(
        id: SettlementId,
        groupId: GroupId,
        from: MemberId,
        to: MemberId,
        amount: Money,
    ): Outcome<Unit> = settleUp(groupId, from, to, amount)

    val deletedSettlements = mutableListOf<SettlementId>()

    override suspend fun deleteSettlement(groupId: GroupId, settlementId: SettlementId): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        deletedSettlements += settlementId
        return Outcome.Success(Unit)
    }

    val lostChanges = MutableStateFlow<LostChanges?>(null)

    override fun observeLostChanges(): Flow<LostChanges?> = lostChanges

    override fun forgetLostChanges() {
        lostChanges.value = null
    }

    /** Set to make the next writes other than `addExpense` fail with this error's code. */
    var writeError: AppError? = null

    suspend fun emit(vararg items: Group) = groups.emit(items.toList())

    suspend fun emitDetails(vararg items: GroupDetails) = details.emit(items.toList())
}
