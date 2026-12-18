package io.github.patrikstar.plaza.feature.split.presentation.groups

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.shared.kernel.Money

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
        // The root screen (onBack = null): a failed load is an inline error with Retry, not a blocking dialog.
        repository.observeGroups().observeScreenContent(
            onBack = null,
            onValue = { groups -> reduce { copy(isLoading = false, groups = groups.map(::toItem)) } },
        )
    }

    override fun onIntent(intent: GroupsIntent) {
        when (intent) {
            is GroupsIntent.GroupClicked -> {
                if (!isOnScreen(intent.groupId)) return
                navigator.navigate(SplitRoute.GroupDetails(intent.groupId))
            }
        }
    }

    /** A stale tap (the row was removed meanwhile) does nothing. */
    private fun isOnScreen(groupId: String): Boolean = currentState.groups.any { it.id == groupId }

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
