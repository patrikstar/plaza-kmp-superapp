package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.split.database.GroupWithChildren
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.database.SplitDemoSeedEntity
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.Settlement
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Split's groups in the app database (ADR-027) until a server exists; then this becomes its offline cache.
 *
 * Every write is a read-modify-write in one `IMMEDIATE` transaction ([DatabaseTransactions]): the group is read as a
 * [GroupDetails], the change is built and checked by the domain model (`GroupDetails.init`), and only then written.
 * A change that doesn't fit the group fails there (`common.unknown` until the server defines codes) and writes
 * nothing. The balance is never stored: it is computed from expenses and settlements on every read.
 *
 * Ids come from [newId] (random UUIDs in the app): stable across restarts, and the server can accept them later.
 * [demoGroups] are added once per install, on first use.
 */
internal class RoomGroupRepository(
    private val dao: SplitDao,
    private val transactions: DatabaseTransactions,
    private val newId: () -> String,
    private val demoGroups: List<GroupDetails> = SampleGroups.details,
    private val currentUser: Member = SampleGroups.currentUser,
) : GroupRepository {

    /** Only saves a write per call once the demo groups are known to be there; a race just repeats a no-op insert. */
    private val demoGroupsAdded = MutableStateFlow(false)

    override fun observeGroups(): Flow<List<Group>> =
        dao.observeGroups()
            .onStart { addDemoGroupsOnce() }
            .map { groups -> groups.map { it.toDomain().group } }
            .distinctUntilChanged()

    // distinctUntilChanged: Room re-emits on any change of the tables; another group's change must not re-render.
    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        dao.observeGroup(id.value)
            .onStart { addDemoGroupsOnce() }
            .map { it?.toDomain() }
            .distinctUntilChanged()

    override suspend fun addExpense(groupId: GroupId, expense: ExpenseDraft): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            group.requireActive(expense)
            val added = expense.toExpense(ExpenseId(newId()))
            group.withExpenses(listOf(added) + group.expenses)
            dao.insertExpense(added.toEntity(groupId, position = dao.nextExpensePosition(groupId.value)))
            dao.insertParticipants(added.participantEntities())
        }

    override suspend fun updateExpense(groupId: GroupId, expenseId: ExpenseId, expense: ExpenseDraft): Outcome<Unit> =
        changeGroup(groupId) { group, stored ->
            val old = group.expenses.firstOrNull { it.id == expenseId } ?: throw NotFound("expense ${expenseId.value}")
            group.requireActive(expense, alsoAllowed = old.involvedMembers())
            val updated = expense.toExpense(expenseId)
            group.withExpenses(group.expenses.map { if (it.id == expenseId) updated else it })
            val position = stored.expenses.first { it.expense.id == expenseId.value }.expense.position
            dao.updateExpense(updated.toEntity(groupId, position))
            dao.replaceParticipants(expenseId.value, updated.participantEntities())
        }

    override suspend fun deleteExpense(groupId: GroupId, expenseId: ExpenseId): Outcome<Unit> =
        changeGroup(groupId) { _, _ -> dao.deleteExpense(groupId.value, expenseId.value) }

    override suspend fun createGroup(group: NewGroup): Outcome<GroupId> = outcomeOf {
        addDemoGroupsOnce()
        transactions.write {
            val id = GroupId(newId())
            val members = listOf(currentUser) +
                group.otherMemberNames.map { Member(MemberId(newId()), it, isMe = false) }
            val created = GroupDetails(
                group = Group(
                    id = id,
                    name = group.name.trim(),
                    currency = group.currency,
                    myBalance = Money.zero(group.currency),
                    memberCount = members.size,
                ),
                members = members,
                expenses = emptyList(),
            )
            insertGroup(created, position = dao.nextGroupPosition())
            id
        }
    }

    override suspend fun addMember(groupId: GroupId, name: String): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            require(name.isNotBlank()) { "A member needs a name" }
            val member = Member(MemberId(newId()), name.trim(), isMe = false)
            group.withMembers(group.members + member)
            dao.insertMembers(listOf(member.toEntity(groupId, position = dao.nextMemberPosition(groupId.value))))
        }

    override suspend fun removeMember(groupId: GroupId, memberId: MemberId, removal: MemberRemoval): Outcome<Unit> =
        changeGroup(groupId) { group, stored ->
            val member = group.members.firstOrNull { it.id == memberId } ?: throw NotFound("member ${memberId.value}")
            if (member.isMe) throw MemberIsMe()
            if (member.isRemoved) return@changeGroup
            // Kept with a flag, not deleted: expenses they paid still need their name (ADR-020).
            val removed = member.copy(isRemoved = true)
            val changed = group.withMembers(group.members.map { if (it.id == memberId) removed else it })
            val redistributed = when (removal) {
                MemberRemoval.KeepShares -> emptyList()
                MemberRemoval.RedistributeShares ->
                    changed.expenses.map { it.withoutParticipant(memberId, currentUser.id) } - changed.expenses.toSet()
            }
            changed.withExpenses(changed.expenses.map { old -> redistributed.firstOrNull { it.id == old.id } ?: old })
            dao.updateMember(
                removed.toEntity(
                    groupId,
                    position = stored.members.first {
                        it.id == memberId.value
                    }.position,
                ),
            )
            redistributed.forEach { dao.replaceParticipants(it.id.value, it.participantEntities()) }
        }

    override suspend fun settleUp(groupId: GroupId, from: MemberId, to: MemberId, amount: Money): Outcome<Unit> =
        settleUp(SettlementId(newId()), groupId, from, to, amount)

    override suspend fun settleUp(
        id: SettlementId,
        groupId: GroupId,
        from: MemberId,
        to: MemberId,
        amount: Money,
    ): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            if (group.settlements.any { it.id == id }) return@changeGroup
            listOf(from, to).forEach { memberId ->
                if (group.members.none { it.id == memberId }) throw NotFound("member ${memberId.value}")
            }
            val settlement = Settlement(id, from, to, amount)
            group.withSettlements(listOf(settlement) + group.settlements)
            dao.insertSettlement(settlement.toEntity(groupId, position = dao.nextSettlementPosition(groupId.value)))
        }

    /**
     * Runs [change] on the group as it is now, in one write transaction: as the domain sees it and as stored (for
     * positions). [change] builds the changed [GroupDetails] first (its `init` checks the change), then writes only
     * what changed.
     */
    private suspend fun changeGroup(
        groupId: GroupId,
        change: suspend (GroupDetails, GroupWithChildren) -> Unit,
    ): Outcome<Unit> = outcomeOf {
        addDemoGroupsOnce()
        transactions.write {
            val stored = dao.group(groupId.value) ?: throw NotFound("group ${groupId.value}")
            change(stored.toDomain(), stored)
        }
    }

    private suspend fun addDemoGroupsOnce() {
        if (demoGroupsAdded.value) return
        transactions.write {
            if (dao.insertDemoSeed(SplitDemoSeedEntity()) == ALREADY_ADDED) return@write
            // The first demo group is the newest: it gets the highest position.
            demoGroups.forEachIndexed { index, details ->
                insertGroup(details, position = (demoGroups.size - index).toLong())
            }
        }
        demoGroupsAdded.value = true
    }

    private suspend fun insertGroup(details: GroupDetails, position: Long) {
        val groupId = details.group.id
        dao.insertGroup(details.group.toEntity(position))
        dao.insertMembers(
            details.members.mapIndexed { index, member ->
                member.toEntity(groupId, position = index + 1)
            },
        )
        // Lists are newest first; the newest gets the highest position.
        details.expenses.forEachIndexed { index, expense ->
            dao.insertExpense(expense.toEntity(groupId, position = (details.expenses.size - index).toLong()))
            dao.insertParticipants(expense.participantEntities())
        }
        details.settlements.forEachIndexed { index, settlement ->
            dao.insertSettlement(settlement.toEntity(groupId, position = (details.settlements.size - index).toLong()))
        }
    }

    private fun GroupDetails.requireActive(expense: ExpenseDraft, alsoAllowed: Set<MemberId> = emptySet()) {
        val allowed = activeMembers.mapTo(HashSet()) { it.id } + alsoAllowed
        require(expense.paidBy in allowed && allowed.containsAll(expense.split.participants)) {
            "Only members still in the group take part in a new expense"
        }
    }

    private fun Expense.involvedMembers(): Set<MemberId> = participants.toSet() + paidBy

    private fun ExpenseDraft.toExpense(id: ExpenseId): Expense = Expense(
        id = id,
        title = title,
        amount = amount,
        paidBy = paidBy,
        split = split,
    )

    // The changed details are built only to be checked by `GroupDetails.init`; what is written is chosen per change.
    private fun GroupDetails.withExpenses(newestFirst: List<Expense>): GroupDetails = copy(expenses = newestFirst)

    private fun GroupDetails.withSettlements(newestFirst: List<Settlement>): GroupDetails =
        copy(settlements = newestFirst)

    private fun GroupDetails.withMembers(changed: List<Member>): GroupDetails =
        copy(group = group.copy(memberCount = changed.count { !it.isRemoved }), members = changed)

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private class MemberIsMe : Exception("The current user can't be removed"), CodedError {
        override val code: String = SplitErrorCodes.MEMBER_IS_ME
    }

    private companion object {
        const val ALREADY_ADDED = -1L
    }
}
