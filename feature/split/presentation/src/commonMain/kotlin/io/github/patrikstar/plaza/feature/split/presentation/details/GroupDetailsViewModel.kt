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

/**
 * One group: balance, members, expenses.
 *
 * [groupId] comes from the route at runtime: `@InjectedParam` tells the Koin Compiler Plugin it is passed with
 * `parametersOf(groupId)` instead of resolved from the graph (Compose: `koinViewModel { parametersOf(…) }`,
 * Swift: `ViewModels.shared.groupDetails(store:groupId:)`). One ViewModel per back stack entry, so a String is enough —
 * no SavedStateHandle needed while routes are not persisted (ADR-016).
 */
public class GroupDetailsViewModel internal constructor(
    @InjectedParam private val groupId: String,
    repository: GroupRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<GroupDetailsUiState, GroupDetailsIntent, GroupDetailsEffect>(GroupDetailsUiState()) {

    init {
        repository.observeGroupDetails(GroupId(groupId)).collectInViewModelScope(
            onError = { error ->
                reduce { copy(isLoading = false) }
                showError(error)
            },
            onValue = { details ->
                reduce { details?.let(::toState) ?: GroupDetailsUiState(isLoading = false, isNotFound = true) }
            },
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
            .sortedWith(compareByDescending<Member> { it.isMe }.thenBy { it.name })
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
