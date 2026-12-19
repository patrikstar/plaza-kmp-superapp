package io.github.patrikstar.plaza.feature.budget.presentation.splitimport

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource

/** The sheet that picks a Split group to import from (ADR-026); the import screen replaces it. */
public class PickSplitGroupViewModel internal constructor(
    split: SplitExpensesSource,
    private val navigator: Navigator,
) : MviViewModel<PickSplitGroupUiState, PickSplitGroupIntent, PickSplitGroupEffect>(PickSplitGroupUiState()) {

    init {
        split.observeGroups().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { groups ->
                reduce {
                    PickSplitGroupUiState(
                        isLoading = false,
                        groups = groups.map { SplitGroupItem(it.id, it.name, it.currency.code) },
                    )
                }
            },
        )
    }

    override fun onIntent(intent: PickSplitGroupIntent) {
        when (intent) {
            is PickSplitGroupIntent.GroupClicked -> {
                if (currentState.groups.none { it.id == intent.groupId }) return
                // The sheet closes first: Back from the import screen returns to the month, not to the sheet.
                navigator.back()
                navigator.navigate(BudgetRoute.ImportFromSplit(intent.groupId))
            }
            PickSplitGroupIntent.CloseClicked -> navigator.back()
        }
    }
}
