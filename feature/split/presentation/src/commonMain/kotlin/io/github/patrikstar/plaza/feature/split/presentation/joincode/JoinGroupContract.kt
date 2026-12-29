package io.github.patrikstar.plaza.feature.split.presentation.joincode

/**
 * @property hasEnded the code doesn't work any more, and there is nothing else to show.
 * @property invitedBy a name.
 * @property names "Which one is you?"; empty when there is nothing to ask.
 * @property choice `null` until something is chosen.
 * @property isNameTaken somebody else has just become who I chose; [names] are up to date again.
 */
public data class JoinGroupUiState(
    val isLoading: Boolean = true,
    val hasEnded: Boolean = false,
    val groupName: String = "",
    val invitedBy: String = "",
    val memberCount: Int = 0,
    val names: List<FreeNameItem> = emptyList(),
    val choice: WhoAmI? = null,
    val isNameTaken: Boolean = false,
) {
    val canJoin: Boolean get() = !isLoading && !hasEnded && (names.isEmpty() || choice != null)
}

public data class FreeNameItem(val memberId: String, val name: String)

public sealed interface WhoAmI {
    /** One of [JoinGroupUiState.names]. */
    public data class Name(val memberId: String) : WhoAmI

    /** None of them: I am added to the group. */
    public data object NewHere : WhoAmI
}

public sealed interface JoinGroupIntent {
    public data object BackClicked : JoinGroupIntent
    public data class Chosen(val choice: WhoAmI) : JoinGroupIntent
    public data object JoinClicked : JoinGroupIntent
}

public sealed interface JoinGroupEffect
