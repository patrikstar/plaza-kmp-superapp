package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.presentation.groups.toBalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.annotation.InjectedParam

/** One group: balance, members, expenses. [groupId] is a runtime parameter from the route (ADR-016). */
public class GroupDetailsViewModel internal constructor(
    @InjectedParam private val groupId: String,
    repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<GroupDetailsUiState, GroupDetailsIntent, GroupDetailsEffect>(GroupDetailsUiState()) {

    init {
        // A failed load or a missing group (deleted elsewhere, stale link): blocking dialog over the skeleton.
        repository.observeGroupDetails(GroupId(groupId)).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details -> if (details == null) showNotFound() else reduce { toState(details) } },
        )
    }

    override fun onIntent(intent: GroupDetailsIntent) {
        when (intent) {
            GroupDetailsIntent.BackClicked -> navigator.back()
            GroupDetailsIntent.AddExpenseClicked -> navigator.navigate(SplitRoute.AddExpense(groupId))
        }
    }

    private fun toState(details: GroupDetails): GroupDetailsUiState = GroupDetailsUiState(
        isLoading = false,
        name = details.group.name,
        balance = details.group.myBalance.toBalanceUi(moneyFormatter),
        members = details.members
            .sortedWith(meFirstThenByName)
            .map { MemberItem(id = it.id.value, name = it.name, isMe = it.isMe) },
        expenses = details.expenses.map { expense ->
            val payer = details.member(expense.paidBy)
            ExpenseItem(
                id = expense.id.value,
                title = expense.title,
                amount = moneyFormatter.formatAbsolute(expense.amount),
                paidBy = if (payer.isMe) PayerUi.You else PayerUi.Member(payer.name),
            )
        },
    )
}

private val meFirstThenByName: Comparator<Member> = compareByDescending<Member> { it.isMe }.thenBy { it.name }
