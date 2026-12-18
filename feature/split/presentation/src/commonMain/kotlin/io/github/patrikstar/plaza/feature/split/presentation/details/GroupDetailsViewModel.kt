package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.presentation.groups.toBalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.meFirstThenByName
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.annotation.InjectedParam

public class GroupDetailsViewModel internal constructor(
    @InjectedParam private val groupId: String,
    private val repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<GroupDetailsUiState, GroupDetailsIntent, GroupDetailsEffect>(GroupDetailsUiState()) {

    init {
        repository.observeGroupDetails(GroupId(groupId)).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details -> if (details == null) showNotFound() else reduce { toState(details) } },
        )
    }

    override fun onIntent(intent: GroupDetailsIntent) {
        when (intent) {
            GroupDetailsIntent.BackClicked -> navigator.back()
            GroupDetailsIntent.AddExpenseClicked -> navigator.navigate(SplitRoute.AddExpense(groupId))
            is GroupDetailsIntent.ExpenseClicked -> {
                if (currentState.expenses.none { it.id == intent.expenseId }) return
                navigator.navigate(SplitRoute.EditExpense(groupId, intent.expenseId))
            }
            GroupDetailsIntent.AddMemberClicked -> navigator.navigate(SplitRoute.AddMember(groupId))
            is GroupDetailsIntent.RemoveMemberClicked -> {
                val member = currentState.members.firstOrNull { it.id == intent.memberId && it.canRemove } ?: return
                showDialog(GroupDetailsDialog.ConfirmRemoveMember(member.id, member.name))
            }
            is GroupDetailsIntent.RemoveMemberConfirmed -> removeMember(intent.memberId, intent.shares)
        }
    }

    private fun removeMember(memberId: String, shares: RemovedMemberShares) {
        dismiss<GroupDetailsDialog.ConfirmRemoveMember>()
        val removal = when (shares) {
            RemovedMemberShares.Redistribute -> MemberRemoval.RedistributeShares
            RemovedMemberShares.Keep -> MemberRemoval.KeepShares
        }
        launchWithLoading {
            repository.removeMember(GroupId(groupId), MemberId(memberId), removal).onError(::showError)
        }
    }

    private fun toState(details: GroupDetails): GroupDetailsUiState = GroupDetailsUiState(
        isLoading = false,
        name = details.group.name,
        balance = details.group.myBalance.toBalanceUi(moneyFormatter),
        members = details.activeMembers
            .sortedWith(meFirstThenByName)
            .map { MemberItem(id = it.id.value, name = it.name, isMe = it.isMe, canRemove = details.canRemove(it.id)) },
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
