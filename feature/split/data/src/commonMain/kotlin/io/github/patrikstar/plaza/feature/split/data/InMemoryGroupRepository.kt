package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.state.updateAndReturn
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
import io.github.patrikstar.plaza.feature.split.domain.myBalance
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Stands in for the backend until it exists. The list is derived from the details of every group, so list and
 * details can never disagree.
 *
 * Every write recomputes the balance from all expenses, like the server will, instead of adjusting it by a delta, so
 * it can't drift. A change that doesn't fit the group fails in `GroupDetails.init` (`common.unknown` until the server
 * defines codes).
 *
 * Lock-free: the whole state, id counter included, is one immutable [State] in a `MutableStateFlow`, changed with
 * compare-and-set. A change is a pure function of the state and may run again if another write gets in first; if it
 * throws, nothing is written.
 */
internal class InMemoryGroupRepository(
    initialDetails: List<GroupDetails> = SampleGroups.details,
    private val currentUser: Member = SampleGroups.currentUser,
) : GroupRepository {

    private val state = MutableStateFlow(State(details = initialDetails, lastIdNumber = 0L))

    override fun observeGroups(): Flow<List<Group>> = state.map { it.details.map { details -> details.group } }

    // distinctUntilChanged: a change in another group must not re-render this group's screen.
    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        state.map { it.details.firstOrNull { details -> details.group.id == id } }.distinctUntilChanged()

    override suspend fun addExpense(groupId: GroupId, expense: ExpenseDraft): Outcome<Unit> =
        updateGroup(groupId) { group, ids ->
            group.requireActive(expense)
            group.withExpenses(listOf(expense.toExpense(ExpenseId(ids.next("expense")))) + group.expenses)
        }

    override suspend fun updateExpense(groupId: GroupId, expenseId: ExpenseId, expense: ExpenseDraft): Outcome<Unit> =
        updateGroup(groupId) { group, _ ->
            val old = group.expenses.firstOrNull { it.id == expenseId } ?: throw NotFound("expense ${expenseId.value}")
            group.requireActive(expense, alsoAllowed = old.involvedMembers())
            group.withExpenses(group.expenses.map { if (it.id == expenseId) expense.toExpense(expenseId) else it })
        }

    override suspend fun deleteExpense(groupId: GroupId, expenseId: ExpenseId): Outcome<Unit> =
        updateGroup(groupId) { group, _ -> group.withExpenses(group.expenses.filterNot { it.id == expenseId }) }

    override suspend fun createGroup(group: NewGroup): Outcome<GroupId> = outcomeOf {
        state.updateAndReturn { current ->
            val ids = Ids(current.lastIdNumber)
            val id = GroupId(ids.next("group"))
            val members =
                listOf(currentUser) + group.otherMemberNames.map { Member(MemberId(ids.next("member")), it, false) }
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
            State(details = listOf(created) + current.details, lastIdNumber = ids.last) to id
        }
    }

    override suspend fun addMember(groupId: GroupId, name: String): Outcome<Unit> =
        updateGroup(groupId) { group, ids ->
            require(name.isNotBlank()) { "A member needs a name" }
            group.withMembers(group.members + Member(MemberId(ids.next("member")), name.trim(), isMe = false))
        }

    override suspend fun removeMember(groupId: GroupId, memberId: MemberId, removal: MemberRemoval): Outcome<Unit> =
        updateGroup(groupId) { group, _ ->
            val member = group.members.firstOrNull { it.id == memberId } ?: throw NotFound("member ${memberId.value}")
            if (member.isMe) throw MemberIsMe()
            if (member.isRemoved) return@updateGroup group
            // Kept with a flag, not deleted: expenses they paid still need their name (ADR-020).
            val withoutMember =
                group.withMembers(group.members.map { if (it.id == memberId) it.copy(isRemoved = true) else it })
            when (removal) {
                MemberRemoval.KeepShares -> withoutMember
                MemberRemoval.RedistributeShares -> withoutMember.withExpenses(
                    withoutMember.expenses.map { it.withoutParticipant(memberId, currentUser.id) },
                )
            }
        }

    override suspend fun settleUp(groupId: GroupId, from: MemberId, to: MemberId, amount: Money): Outcome<Unit> =
        updateGroup(groupId) { group, ids ->
            listOf(from, to).forEach { id ->
                if (group.members.none { it.id == id }) throw NotFound("member ${id.value}")
            }
            val settlement = Settlement(SettlementId(ids.next("settlement")), from, to, amount)
            group.withSettlements(listOf(settlement) + group.settlements)
        }

    /** [change] must be pure: it may run again on a newer state (see [State]). */
    private fun updateGroup(groupId: GroupId, change: (GroupDetails, Ids) -> GroupDetails): Outcome<Unit> =
        outcomeOf {
            state.update { current ->
                val index = current.details.indexOfFirst { it.group.id == groupId }
                if (index < 0) throw NotFound("group ${groupId.value}")
                val ids = Ids(current.lastIdNumber)
                val changed = change(current.details[index], ids)
                State(
                    details = current.details.toMutableList().apply { set(index, changed) },
                    lastIdNumber = ids.last,
                )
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

    /**
     * Everything the repository holds. [lastIdNumber] lives here, not in a `var`, so a write that is retried can't
     * use up ids twice.
     */
    private data class State(val details: List<GroupDetails>, val lastIdNumber: Long)

    /**
     * Hands out ids for one attempt of a write, starting after [State.lastIdNumber]; the write stores [last] back.
     * Unique for the life of the repository, also after deletions; the server assigns real ids later.
     */
    private class Ids(start: Long) {
        var last: Long = start
            private set

        fun next(prefix: String): String = "$prefix-${++last}"
    }

    private fun GroupDetails.withExpenses(newestFirst: List<Expense>): GroupDetails =
        copy(expenses = newestFirst).withRecomputedBalance()

    private fun GroupDetails.withSettlements(newestFirst: List<Settlement>): GroupDetails =
        copy(settlements = newestFirst).withRecomputedBalance()

    private fun GroupDetails.withRecomputedBalance(): GroupDetails =
        copy(group = group.copy(myBalance = myBalance(members, expenses, group.currency, settlements)))

    private fun GroupDetails.withMembers(changed: List<Member>): GroupDetails =
        copy(group = group.copy(memberCount = changed.count { !it.isRemoved }), members = changed)

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private class MemberIsMe : Exception("The current user can't be removed"), CodedError {
        override val code: String = SplitErrorCodes.MEMBER_IS_ME
    }
}
