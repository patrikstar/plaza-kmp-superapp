package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.api.SplitExpenseShare
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.feature.split.api.SplitGroupSummary
import io.github.patrikstar.plaza.feature.split.api.SplitPeopleSource
import io.github.patrikstar.plaza.feature.split.api.SplitPerson
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Split's groups for other mini-apps (ADR-026, ADR-030): the repository's data, reduced to my side of it, and the
 * people in them.
 */
internal class GroupRepositoryExpensesSource(
    private val repository: GroupRepository,
) : SplitExpensesSource, SplitPeopleSource {

    /** Starts empty: whoever sends money must not wait for the first sync of the groups. */
    override fun observePeople(): Flow<List<SplitPerson>> =
        observeAllDetails().map(::peopleIn).onStart { emit(emptyList()) }.distinctUntilChanged()

    private fun peopleIn(all: List<GroupDetails>): List<SplitPerson> =
        all.flatMap { details ->
            details.members.filter { !it.isMe && !it.isRemoved }
                .map { SplitPerson(name = it.name, groupName = details.group.name) }
        }
            .distinctBy { it.name }
            .sortedBy { it.name.lowercase() }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeAllDetails(): Flow<List<GroupDetails>> = repository.observeGroups().flatMapLatest { groups ->
        if (groups.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(groups.map { repository.observeGroupDetails(it.id) }) { it.filterNotNull() }
        }
    }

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
                val myShare = expense.shares()[me]?.takeIf { it.isPositive } ?: return@mapNotNull null
                SplitExpenseShare(
                    expenseId = expense.id.value,
                    title = expense.title,
                    myShare = myShare,
                    bankPaymentId = expense.bankPaymentId,
                )
            },
        )
    }
}
