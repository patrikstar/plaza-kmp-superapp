package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.api.SplitExpenseShare
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.feature.split.api.SplitGroupSummary
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Split's groups for other mini-apps (ADR-026): the repository's data, reduced to my side of it. */
internal class GroupRepositoryExpensesSource(private val repository: GroupRepository) : SplitExpensesSource {

    override fun observeGroups(): Flow<List<SplitGroupSummary>> =
        repository.observeGroups().map { groups -> groups.map { it.toSummary() } }

    override fun observeMyShares(groupId: String): Flow<SplitGroupShares?> =
        repository.observeGroupDetails(GroupId(groupId)).map { it?.toShares() }

    private fun Group.toSummary() = SplitGroupSummary(id = id.value, name = name, currency = currency)

    private fun GroupDetails.toShares(): SplitGroupShares {
        val me = members.first { it.isMe }.id
        return SplitGroupShares(
            group = group.toSummary(),
            shares = expenses.mapNotNull { expense ->
                // Not a participant, or a share that rounded to nothing: it cost me nothing.
                val myShare = expense.shares(me)[me]?.takeIf { it.isPositive } ?: return@mapNotNull null
                SplitExpenseShare(expenseId = expense.id.value, title = expense.title, myShare = myShare)
            },
        )
    }
}
