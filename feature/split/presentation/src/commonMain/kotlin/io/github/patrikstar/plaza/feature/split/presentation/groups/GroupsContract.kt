package io.github.patrikstar.plaza.feature.split.presentation.groups

public data class GroupsUiState(
    val isLoading: Boolean = true,
    val groups: List<GroupItem> = emptyList(),
    /** Over all groups, one unsigned amount per currency: different currencies are never added up. */
    val owedToMe: List<String> = emptyList(),
    val owedByMe: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && groups.isEmpty()
}

/** [id] is a String, not `GroupId`: one less Kotlin type for Swift. */
public data class GroupItem(
    val id: String,
    val name: String,
    val memberCount: Int,
    val balance: BalanceUi,
)

/** The UI localizes the label by case; [YouAreOwed.amount] and [YouOwe.amount] are signed: "+₴ 230,00". */
public sealed interface BalanceUi {
    public data class YouAreOwed(val amount: String) : BalanceUi
    public data class YouOwe(val amount: String) : BalanceUi
    public data object Settled : BalanceUi
}

public sealed interface GroupsIntent {
    public data class GroupClicked(val groupId: String) : GroupsIntent

    public data object CreateGroupClicked : GroupsIntent

    /** Back to the main screen (Compose). On SwiftUI Groups is still the root until its shell catches up (ROADMAP). */
    public data object BackClicked : GroupsIntent
}

public sealed interface GroupsEffect
