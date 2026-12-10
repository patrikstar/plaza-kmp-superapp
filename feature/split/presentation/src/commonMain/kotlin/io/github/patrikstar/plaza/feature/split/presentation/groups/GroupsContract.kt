package io.github.patrikstar.plaza.feature.split.presentation.groups

/**
 * Groups list screen contract (ADR-005). Plain Kotlin types only: Strings, Ints, Booleans, Lists, sealed interfaces —
 * everything maps cleanly to Swift (sealed interfaces become exhaustive enums via SKIE `onEnum(of:)`).
 */
public data class GroupsUiState(
    val isLoading: Boolean = true,
    val groups: List<GroupItem> = emptyList(),
) {
    /** Loaded, and there is nothing to show — the UI renders the empty state. */
    val isEmpty: Boolean get() = !isLoading && groups.isEmpty()
}

/**
 * One row. Amounts arrive formatted (locale-aware); labels like "You are owed" do NOT — the UI picks a localized
 * string by the [BalanceUi] case, so the presentation layer stays free of UI copy.
 * [id] is a String rather than `GroupId`: one less Kotlin type for Swift to deal with.
 */
public data class GroupItem(
    val id: String,
    val name: String,
    val memberCount: Int,
    val balance: BalanceUi,
)

/** My balance in a group, as the UI needs it: which case + the signed amount text ("+₴ 230,00", "−₴ 1 450,00"). */
public sealed interface BalanceUi {
    public data class YouAreOwed(val amount: String) : BalanceUi
    public data class YouOwe(val amount: String) : BalanceUi
    public data object Settled : BalanceUi
}

public sealed interface GroupsIntent {
    public data class GroupClicked(val groupId: String) : GroupsIntent
}

/** One-off effects. Carry data, not text: the UI localizes the message. */
public sealed interface GroupsEffect {
    /** Temporary until the group details screen exists (navigation goes through Navigator, not effects). */
    public data class ShowGroupDetailsComingSoon(val groupName: String) : GroupsEffect
}
