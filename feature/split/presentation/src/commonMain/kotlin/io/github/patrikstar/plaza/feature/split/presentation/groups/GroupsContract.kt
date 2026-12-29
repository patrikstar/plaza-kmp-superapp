package io.github.patrikstar.plaza.feature.split.presentation.groups

public data class GroupsUiState(
    val isLoading: Boolean = true,
    val groups: List<GroupItem> = emptyList(),
    /** Over all groups, one unsigned amount per currency: different currencies are never added up. */
    val owedToMe: List<String> = emptyList(),
    val owedByMe: List<String> = emptyList(),
    /** Shown until [GroupsIntent.LostChangesSeen]. */
    val lostChanges: LostChangesUi? = null,
    /** Wait for an answer, the newest first. */
    val invitations: List<InvitationItem> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && groups.isEmpty() && invitations.isEmpty()
}

/**
 * What I did in a group and the server didn't take (ADR-053). [isGroupGone]: I am not in the group any more; otherwise it is
 * shown as the others see it.
 */
public data class LostChangesUi(val groupName: String, val isGroupGone: Boolean)

/**
 * [id] is a String, not `GroupId`: one less Kotlin type for Swift. [isUnsent]: something in the group is only on this device
 * so far.
 */
public data class GroupItem(
    val id: String,
    val name: String,
    val memberCount: Int,
    val balance: BalanceUi,
    val isUnsent: Boolean = false,
)

/** Somebody asks me to join their group. [invitedBy] is a name. */
public data class InvitationItem(val id: String, val groupName: String, val invitedBy: String, val memberCount: Int)

/** The UI localizes the label by case; [YouAreOwed.amount] and [YouOwe.amount] are signed: "+₴ 230,00". */
public sealed interface BalanceUi {
    public data class YouAreOwed(val amount: String) : BalanceUi
    public data class YouOwe(val amount: String) : BalanceUi
    public data object Settled : BalanceUi
}

public sealed interface GroupsIntent {
    public data class GroupClicked(val groupId: String) : GroupsIntent

    public data object CreateGroupClicked : GroupsIntent

    /** Opens the camera, to join a group with its QR code. */
    public data object ScanCodeClicked : GroupsIntent

    public data class AcceptInvitationClicked(val invitationId: String) : GroupsIntent

    public data class DeclineInvitationClicked(val invitationId: String) : GroupsIntent

    public data object LostChangesSeen : GroupsIntent

    /** Back to the main screen (Compose). On SwiftUI Groups is still the root until its shell catches up (ROADMAP). */
    public data object BackClicked : GroupsIntent
}

public sealed interface GroupsEffect
