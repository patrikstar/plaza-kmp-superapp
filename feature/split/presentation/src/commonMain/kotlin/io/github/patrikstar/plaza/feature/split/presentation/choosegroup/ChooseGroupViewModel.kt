package io.github.patrikstar.plaza.feature.split.presentation.choosegroup

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.annotation.InjectedParam

/** The sheet between a payment of the bank and the expense form (ADR-054). The next sheet replaces it. */
public class ChooseGroupViewModel internal constructor(
    @InjectedParam private val route: SplitRoute.ChooseGroup,
    repository: GroupRepository,
    moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ChooseGroupUiState, ChooseGroupIntent, ChooseGroupEffect>(
    ChooseGroupUiState(
        paymentTitle = route.payment.title,
        paymentAmount = moneyFormatter.formatAbsolute(route.payment.amount),
    ),
) {

    init {
        repository.observeGroups().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { groups ->
                reduce {
                    copy(
                        isLoading = false,
                        groups = groups.map { ChooseGroupItem(it.id.value, it.name, it.memberCount) },
                    )
                }
            },
        )
    }

    override fun onIntent(intent: ChooseGroupIntent) {
        when (intent) {
            is ChooseGroupIntent.GroupClicked -> {
                if (currentState.groups.none { it.id == intent.groupId }) return
                replaceWith(SplitRoute.AddExpense(intent.groupId, route.payment))
            }
            ChooseGroupIntent.CreateGroupClicked -> replaceWith(SplitRoute.CreateGroup(route.payment))
            ChooseGroupIntent.CloseClicked -> navigator.back()
        }
    }

    private fun replaceWith(next: SplitRoute) {
        navigator.back()
        navigator.navigate(next)
    }
}
