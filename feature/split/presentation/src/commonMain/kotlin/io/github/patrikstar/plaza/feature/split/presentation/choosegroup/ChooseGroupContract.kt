package io.github.patrikstar.plaza.feature.split.presentation.choosegroup

/** Which group a payment of the bank becomes an expense of (ADR-054). [paymentAmount] is formatted, in its own currency. */
public data class ChooseGroupUiState(
    val isLoading: Boolean = true,
    val paymentTitle: String = "",
    val paymentAmount: String = "",
    val groups: List<ChooseGroupItem> = emptyList(),
) {
    val hasNoGroups: Boolean get() = !isLoading && groups.isEmpty()
}

public data class ChooseGroupItem(
    val id: String,
    val name: String,
    val memberCount: Int,
)

public sealed interface ChooseGroupIntent {
    public data class GroupClicked(val groupId: String) : ChooseGroupIntent

    public data object CreateGroupClicked : ChooseGroupIntent

    public data object CloseClicked : ChooseGroupIntent
}

public sealed interface ChooseGroupEffect
