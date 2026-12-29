package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.presentation.groups.toBalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.meFirstThenByName
import io.github.patrikstar.plaza.feature.split.presentation.navigation.MoveExpensesToBudget
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

public class GroupDetailsViewModel internal constructor(
    @InjectedParam private val groupId: String,
    private val repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
    private val moveExpensesToBudget: MoveExpensesToBudget,
) : MviViewModel<GroupDetailsUiState, GroupDetailsIntent, GroupDetailsEffect>(GroupDetailsUiState()) {

    init {
        val lostHere = repository.observeLostChanges().map { it?.groupId?.value == groupId }
        combine(repository.observeGroupDetails(GroupId(groupId)), lostHere, ::Pair).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { (details, hasLostChanges) ->
                if (details == null) showNotFound() else reduce { toState(details, hasLostChanges) }
            },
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
            is GroupDetailsIntent.TransferClicked -> {
                if (currentState.transfers.none { it.fromId == intent.fromId && it.toId == intent.toId }) return
                navigator.navigate(SplitRoute.SettleUp(groupId, intent.fromId, intent.toId))
            }
            is GroupDetailsIntent.RemoveMemberClicked -> {
                val member = currentState.members.firstOrNull { it.id == intent.memberId && it.canRemove } ?: return
                showDialog(GroupDetailsDialog.ConfirmRemoveMember(member.id, member.name))
            }
            is GroupDetailsIntent.RemoveMemberConfirmed -> removeMember(intent.memberId, intent.shares)
            GroupDetailsIntent.LostChangesSeen -> repository.forgetLostChanges()
            GroupDetailsIntent.MoveToBudgetClicked -> {
                if (!currentState.canMoveToBudget) return
                moveExpensesToBudget.open(groupId)
            }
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

    private fun toState(details: GroupDetails, hasLostChanges: Boolean): GroupDetailsUiState {
        val balances = details.balances()
        return GroupDetailsUiState(
            isLoading = false,
            name = details.group.name,
            balance = details.group.myBalance.toBalanceUi(moneyFormatter),
            members = details.activeMembers
                .sortedWith(meFirstThenByName)
                .map { member ->
                    MemberItem(
                        id = member.id.value,
                        name = member.name,
                        isMe = member.isMe,
                        canRemove = details.canRemove(member.id),
                        balance = balances.getValue(member.id).toBalanceUi(moneyFormatter),
                    )
                },
            transfers = details.suggestedTransfers().map { transfer ->
                TransferItem(
                    fromId = transfer.from.value,
                    from = details.member(transfer.from).toPersonUi(),
                    toId = transfer.to.value,
                    to = details.member(transfer.to).toPersonUi(),
                    amount = moneyFormatter.formatAbsolute(transfer.amount),
                )
            },
            expenses = details.expenses.map { expense ->
                ExpenseItem(
                    id = expense.id.value,
                    title = expense.title,
                    amount = moneyFormatter.formatAbsolute(expense.amount),
                    paidBy = details.member(expense.paidBy).toPersonUi(),
                    isUnsent = expense.isUnsent,
                )
            },
            settlements = details.settlements.map { settlement ->
                SettlementItem(
                    id = settlement.id.value,
                    from = details.member(settlement.from).toPersonUi(),
                    to = details.member(settlement.to).toPersonUi(),
                    amount = moneyFormatter.formatAbsolute(settlement.amount),
                    isUnsent = settlement.isUnsent,
                )
            },
            hasLostChanges = hasLostChanges,
        )
    }
}

internal fun Member.toPersonUi(): PersonUi = if (isMe) PersonUi.You else PersonUi.Member(name)
