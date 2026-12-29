package io.github.patrikstar.plaza.feature.split.presentation.groups

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.combine

/** `internal constructor`: only DI creates it, so the domain [GroupRepository] stays out of the Swift header. */
public class GroupsViewModel internal constructor(
    private val repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<GroupsUiState, GroupsIntent, GroupsEffect>(GroupsUiState()) {

    init {
        // `onBack = null` keeps the inline error of a root screen (ADR-017 Amendment 2): it is still the root on
        // SwiftUI, and on Compose system Back leaves it either way.
        combine(repository.observeGroups(), repository.observeLostChanges(), ::Pair).observeScreenContent(
            onBack = null,
            onValue = { (groups, lostChanges) -> show(groups, lostChanges) },
        )
    }

    override fun onIntent(intent: GroupsIntent) {
        when (intent) {
            is GroupsIntent.GroupClicked -> {
                if (!isOnScreen(intent.groupId)) return
                navigator.navigate(SplitRoute.GroupDetails(intent.groupId))
            }
            GroupsIntent.CreateGroupClicked -> navigator.navigate(SplitRoute.CreateGroup())
            GroupsIntent.LostChangesSeen -> repository.forgetLostChanges()
            GroupsIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(groups: List<Group>, lostChanges: LostChanges?) {
        val balances = groups.map { it.myBalance }
        reduce {
            copy(
                isLoading = false,
                groups = groups.map(::toItem),
                owedToMe = balances.filter { it.isPositive }.totals(),
                owedByMe = balances.filter { it.isNegative }.totals(),
                lostChanges = lostChanges?.let { LostChangesUi(it.groupName, it.isGroupGone) },
            )
        }
    }

    private fun List<Money>.totals(): List<String> =
        groupBy { it.currency }.values.map { moneyFormatter.formatAbsolute(it.reduce(Money::plus)) }

    /** A tap on a row that was removed meanwhile does nothing. */
    private fun isOnScreen(groupId: String): Boolean = currentState.groups.any { it.id == groupId }

    private fun toItem(group: Group): GroupItem = GroupItem(
        id = group.id.value,
        name = group.name,
        memberCount = group.memberCount,
        balance = group.myBalance.toBalanceUi(moneyFormatter),
        isUnsent = group.hasUnsentChanges,
    )
}

internal fun Money.toBalanceUi(formatter: MoneyFormatter): BalanceUi = when {
    isPositive -> BalanceUi.YouAreOwed(formatter.formatSigned(this))
    isNegative -> BalanceUi.YouOwe(formatter.formatSigned(this))
    else -> BalanceUi.Settled
}
