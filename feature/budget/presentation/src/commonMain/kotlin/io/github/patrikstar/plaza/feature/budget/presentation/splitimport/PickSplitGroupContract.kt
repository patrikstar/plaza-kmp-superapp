package io.github.patrikstar.plaza.feature.budget.presentation.splitimport

/** Split's groups, in Split's order. */
public data class PickSplitGroupUiState(
    val isLoading: Boolean = true,
    val groups: List<SplitGroupItem> = emptyList(),
) {
    val hasNoGroups: Boolean get() = !isLoading && groups.isEmpty()
}

public data class SplitGroupItem(
    val id: String,
    val name: String,
    val currencyCode: String,
)

public sealed interface PickSplitGroupIntent {
    public data class GroupClicked(val groupId: String) : PickSplitGroupIntent

    public data object CloseClicked : PickSplitGroupIntent
}

public sealed interface PickSplitGroupEffect
