package io.github.patrikstar.plaza.feature.split.presentation.groups

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Groups list. `internal constructor`: only DI (step 7.4) creates it, so [GroupRepository] — a domain type —
 * never appears in this module's public API or in the Swift header. The class itself is public: UIs hold it.
 */
public class GroupsViewModel internal constructor(
    repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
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
                // Only ids that are on screen: a stale tap (row removed meanwhile) does nothing.
                if (currentState.groups.none { it.id == intent.groupId }) return
                navigator.navigate(SplitRoute.GroupDetails(intent.groupId))
            }
        }
    }

    private fun toItem(group: Group): GroupItem = GroupItem(
        id = group.id.value,
        name = group.name,
        memberCount = group.memberCount,
        balance = group.myBalance.toBalanceUi(moneyFormatter),
    )
}

/** My balance -> UI case + signed text. Shared by the list and the details screen. */
internal fun Money.toBalanceUi(formatter: MoneyFormatter): BalanceUi = when {
    isPositive -> BalanceUi.YouAreOwed(formatter.formatSigned(this))
    isNegative -> BalanceUi.YouOwe(formatter.formatSigned(this))
    else -> BalanceUi.Settled
}
