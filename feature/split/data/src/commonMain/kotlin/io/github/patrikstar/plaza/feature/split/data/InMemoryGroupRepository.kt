package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.feature.split.domain.myBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Temporary [GroupRepository] backed by memory — lets presentation and both UIs be built before the backend exists.
 * Replaced later by a Ktor + database implementation; nothing outside this module will notice (it only sees the
 * interface). `internal`: other modules get it through DI (step 7.4), never by name.
 *
 * One state holds the details of every group; the list is derived from it, so list and details can never disagree.
 */
internal class InMemoryGroupRepository(
    initialDetails: List<GroupDetails> = SampleGroups.details,
) : GroupRepository {

    private val details = MutableStateFlow(initialDetails)

    override fun observeGroups(): Flow<List<Group>> = details.map { all -> all.map { it.group } }

    // distinctUntilChanged: a change in ANOTHER group must not re-render this group's screen.
    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        details.map { all -> all.firstOrNull { it.group.id == id } }.distinctUntilChanged()

    /**
     * Atomic (`update` retries on a concurrent change). The balance is recomputed from ALL expenses — what the server
     * will do — instead of adjusted by a delta, so it can't drift. Validation is `GroupDetails`' own `init`:
     * a payer or participant from another group, or another currency, throws — `outcomeOf` turns that into a
     * failure (`common.unknown` until the server defines codes for these cases). A missing group (deleted while the
     * form was open) is `common.resource.not_found`.
     */
    override suspend fun addExpense(groupId: GroupId, expense: NewExpense): Outcome<Unit> = outcomeOf {
        details.update { all ->
            val index = all.indexOfFirst { it.group.id == groupId }
            if (index < 0) throw GroupNotFound(groupId)
            all.toMutableList().apply { set(index, all[index].withExpense(expense)) }
        }
    }

    private fun GroupDetails.withExpense(new: NewExpense): GroupDetails {
        val expense = Expense(
            // Unique within the group while expenses are never deleted; the server assigns real ids later.
            id = ExpenseId("${group.id.value}-${expenses.size + 1}"),
            title = new.title,
            amount = new.amount,
            paidBy = new.paidBy,
            participants = new.participants,
        )
        // Newest first, like the server will return them.
        val newExpenses = listOf(expense) + expenses
        return copy(
            group = group.copy(myBalance = myBalance(members, newExpenses, group.currency)),
            expenses = newExpenses,
        )
    }

    /** Thrown inside `outcomeOf`, so callers get its [code], never the exception. */
    private class GroupNotFound(id: GroupId) : Exception("No group ${id.value}"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }
}
