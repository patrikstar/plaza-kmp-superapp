package io.github.patrikstar.plaza.feature.split.presentation.groups

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Groups list. `internal constructor`: only DI (step 7.4) creates it, so [GroupRepository] — a domain type —
 * never appears in this module's public API or in the Swift header. The class itself is public: UIs hold it.
 */
public class GroupsViewModel internal constructor(
    repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
) : MviViewModel<GroupsUiState, GroupsIntent, GroupsEffect>(GroupsUiState()) {

    init {
        // Collected for the ViewModel's whole life; cancelled automatically when it is cleared.
        // The repository is the source of truth — the state just mirrors it.
        repository.observeGroups()
            .onEach { groups -> reduce { copy(isLoading = false, groups = groups.map(::toItem)) } }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: GroupsIntent) {
        when (intent) {
            is GroupsIntent.GroupClicked -> {
                val group = currentState.groups.firstOrNull { it.id == intent.groupId } ?: return
                emit(GroupsEffect.ShowGroupDetailsComingSoon(group.name))
            }
        }
    }

    private fun toItem(group: Group): GroupItem = GroupItem(
        id = group.id.value,
        name = group.name,
        memberCount = group.memberCount,
        balance = when {
            group.myBalance.isPositive -> BalanceUi.YouAreOwed(moneyFormatter.formatSigned(group.myBalance))
            group.myBalance.isNegative -> BalanceUi.YouOwe(moneyFormatter.formatSigned(group.myBalance))
            else -> BalanceUi.Settled
        },
    )
}
