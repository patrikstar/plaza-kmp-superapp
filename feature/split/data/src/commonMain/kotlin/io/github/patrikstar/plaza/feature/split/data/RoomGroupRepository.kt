package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.split.database.GroupWithChildren
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxEntity
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxKind
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.Settlement
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Split's groups in the app database (ADR-027). What I do is written here and queued for the server in the same
 * transaction; [SplitSync] sends it, and brings what the others do (ADR-053).
 *
 * Every write is a read-modify-write in one `IMMEDIATE` transaction ([DatabaseTransactions]): the group is read as a
 * [GroupDetails], the change is built and checked by the domain model (`GroupDetails.init`), and only then written.
 * A change that doesn't fit the group fails there (`common.unknown`: the forms don't let it through) and writes
 * nothing. The balance is never stored: it is computed from expenses and settlements on every read.
 *
 * Ids come from [newId] (random UUIDs in the app): stable across restarts, and the server keeps them.
 */
internal class RoomGroupRepository(
    private val dao: SplitDao,
    private val transactions: DatabaseTransactions,
    private val sync: SplitSync,
    private val newId: () -> String,
) : GroupRepository {

    /** Read anew when the first sync ends: only then does an empty table mean that there are no groups. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeGroups(): Flow<List<Group>> =
        sync.state.flatMapLatest { state ->
            dao.observeGroups()
                .filter { it.isNotEmpty() || state != SyncState.NotYet }
                .map { groups -> groups.map { it.toDomain(showsUnsent = state == SyncState.Behind).group } }
        }.distinctUntilChanged()

    override suspend fun refresh(): Outcome<Unit> = sync.sync()

    // distinctUntilChanged: Room re-emits on any change of the tables; another group's change must not re-render.
    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        combine(dao.observeGroup(id.value), sync.state) { stored, state ->
            stored?.toDomain(showsUnsent = state == SyncState.Behind)
        }.distinctUntilChanged()

    override suspend fun addExpense(groupId: GroupId, expense: ExpenseDraft): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            group.requireActive(expense)
            if (expense.bankPaymentId?.let { dao.hasExpenseOf(it) } == true) throw PaymentAlreadySplit()
            val added = expense.toExpense(ExpenseId(newId()), expense.bankPaymentId)
            group.withExpenses(listOf(added) + group.expenses)
            dao.insertExpense(added.toEntity(groupId, position = dao.nextExpensePosition(groupId.value)))
            dao.insertParticipants(added.participantEntities())
            enqueue(groupId, SplitOutboxKind.EXPENSE, added.id.value, changeId = newId())
        }

    override suspend fun updateExpense(groupId: GroupId, expenseId: ExpenseId, expense: ExpenseDraft): Outcome<Unit> =
        changeGroup(groupId) { group, stored ->
            val old = group.expenses.firstOrNull { it.id == expenseId } ?: throw NotFound("expense ${expenseId.value}")
            group.requireActive(expense, alsoAllowed = old.involvedMembers())
            val unchanged = expense.toExpense(expenseId, old.bankPaymentId).copy(changedBy = old.changedBy)
            if (unchanged == old) return@changeGroup
            val updated = unchanged.copy(changedBy = group.members.first { it.isMe }.id)
            group.withExpenses(group.expenses.map { if (it.id == expenseId) updated else it })
            val position = stored.expenses.first { it.expense.id == expenseId.value }.expense.position
            dao.updateExpense(updated.toEntity(groupId, position))
            dao.replaceParticipants(expenseId.value, updated.participantEntities())
            enqueue(groupId, SplitOutboxKind.EXPENSE, expenseId.value, changeId = newId())
        }

    override suspend fun deleteExpense(groupId: GroupId, expenseId: ExpenseId): Outcome<Unit> =
        changeGroup(groupId) { _, _ ->
            val isDeleted = dao.deleteExpense(groupId.value, expenseId.value) > 0
            if (isDeleted) enqueue(groupId, SplitOutboxKind.EXPENSE_DELETION, expenseId.value)
        }

    override suspend fun createGroup(group: NewGroup): Outcome<GroupId> = outcomeOf {
        transactions.write {
            val id = GroupId(newId())
            // The name is never shown (the UI says "You"), and the server takes it from the profile.
            val me = Member(MemberId(newId()), "Me", isMe = true, hasAccount = true, isOwner = true)
            val members = listOf(me) +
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
            dao.insertGroup(created.group.toEntity(position = dao.nextGroupPosition()))
            dao.insertMembers(members.mapIndexed { index, member -> member.toEntity(id, position = index + 1) })
            enqueue(id, SplitOutboxKind.GROUP, id.value)
            (members - me).forEach { enqueue(id, SplitOutboxKind.MEMBER, it.id.value) }
            id
        }
    }

    override suspend fun addMember(groupId: GroupId, name: String): Outcome<MemberId> =
        changeGroup(groupId) { group, _ ->
            require(name.isNotBlank()) { "A member needs a name" }
            val member = Member(MemberId(newId()), name.trim(), isMe = false)
            group.withMembers(group.members + member)
            dao.insertMembers(listOf(member.toEntity(groupId, position = dao.nextMemberPosition(groupId.value))))
            enqueue(groupId, SplitOutboxKind.MEMBER, member.id.value)
            member.id
        }

    override suspend fun removeMember(groupId: GroupId, memberId: MemberId, removal: MemberRemoval): Outcome<Unit> =
        changeGroup(groupId) { group, stored ->
            val member = group.members.firstOrNull { it.id == memberId } ?: throw NotFound("member ${memberId.value}")
            if (member.isMe) throw MemberIsMe()
            if (member.isRemoved) return@changeGroup
            require(group.canRemove(memberId)) { "Only the owner removes others" }
            // Kept with a flag, not deleted: expenses they paid still need their name (ADR-020).
            val removed = member.copy(isRemoved = true, invitedBy = null)
            val changed = group.withMembers(group.members.map { if (it.id == memberId) removed else it })
            val redistributed = when (removal) {
                MemberRemoval.KeepShares -> emptyList()
                MemberRemoval.RedistributeShares ->
                    changed.expenses.map { it.withoutParticipant(memberId) } - changed.expenses.toSet()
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
            // The server splits the shares itself: it also knows expenses that aren't here yet.
            val kind = when (removal) {
                MemberRemoval.KeepShares -> SplitOutboxKind.MEMBER_REMOVAL
                MemberRemoval.RedistributeShares -> SplitOutboxKind.MEMBER_REMOVAL_REDISTRIBUTED
            }
            enqueue(groupId, kind, memberId.value)
        }

    override suspend fun settleUp(groupId: GroupId, from: MemberId, to: MemberId, amount: Money): Outcome<Unit> =
        settleUp(SettlementId(newId()), groupId, from, to, amount, isBankPayment = false)

    override suspend fun settleUp(
        id: SettlementId,
        groupId: GroupId,
        from: MemberId,
        to: MemberId,
        amount: Money,
    ): Outcome<Unit> = settleUp(id, groupId, from, to, amount, isBankPayment = true)

    private suspend fun settleUp(
        id: SettlementId,
        groupId: GroupId,
        from: MemberId,
        to: MemberId,
        amount: Money,
        isBankPayment: Boolean,
    ): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            if (group.settlements.any { it.id == id }) return@changeGroup
            val (payer, receiver) = listOf(from, to).map { memberId ->
                group.members.firstOrNull { it.id == memberId || (memberId == FormerMe && it.isMe) }?.id
                    ?: throw NotFound("member ${memberId.value}")
            }
            val settlement = Settlement(id, payer, receiver, amount, isBankPayment)
            group.withSettlements(listOf(settlement) + group.settlements)
            dao.insertSettlement(
                settlement.toEntity(groupId, position = dao.nextSettlementPosition(groupId.value)),
            )
            enqueue(groupId, SplitOutboxKind.SETTLEMENT, id.value)
        }

    override suspend fun deleteSettlement(groupId: GroupId, settlementId: SettlementId): Outcome<Unit> =
        changeGroup(groupId) { group, _ ->
            val settlement = group.settlements.firstOrNull { it.id == settlementId } ?: return@changeGroup
            require(!settlement.isBankPayment) { "The money has moved" }
            dao.deleteSettlement(groupId.value, settlementId.value)
            enqueue(groupId, SplitOutboxKind.SETTLEMENT_DELETION, settlementId.value)
        }

    override fun observeLostChanges(): Flow<LostChanges?> = sync.lostChanges

    override fun forgetLostChanges() = sync.forgetLostChanges()

    private suspend fun enqueue(groupId: GroupId, kind: String, itemId: String, changeId: String? = null) =
        dao.enqueue(
            listOf(SplitOutboxEntity(groupId = groupId.value, kind = kind, itemId = itemId, changeId = changeId)),
        )

    /**
     * Runs [change] on the group as it is now, in one write transaction: as the domain sees it and as stored (for
     * positions). [change] builds the changed [GroupDetails] first (its `init` checks the change), then writes only
     * what changed.
     */
    private suspend fun <T> changeGroup(
        groupId: GroupId,
        change: suspend (GroupDetails, GroupWithChildren) -> T,
    ): Outcome<T> = outcomeOf {
        transactions.write {
            val stored = dao.group(groupId.value) ?: throw NotFound("group ${groupId.value}")
            change(stored.toDomain(), stored)
        }
    }

    private fun GroupDetails.requireActive(expense: ExpenseDraft, alsoAllowed: Set<MemberId> = emptySet()) {
        val allowed = activeMembers.mapTo(HashSet()) { it.id } + alsoAllowed
        require(expense.paidBy in allowed && allowed.containsAll(expense.split.participants)) {
            "Only members still in the group take part in a new expense"
        }
    }

    private fun Expense.involvedMembers(): Set<MemberId> = participants.toSet() + paidBy

    private fun ExpenseDraft.toExpense(id: ExpenseId, bankPaymentId: String?): Expense = Expense(
        id = id,
        title = title,
        amount = amount,
        paidBy = paidBy,
        split = split,
        bankPaymentId = bankPaymentId,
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

    private class PaymentAlreadySplit : Exception("The payment is an expense already"), CodedError {
        override val code: String = SplitErrorCodes.PAYMENT_ALREADY_SPLIT
    }

    private companion object {
        /** What I was in every group before ADR-053: a payment to settle a debt may have left with this id. */
        val FormerMe = MemberId("me")
    }
}
