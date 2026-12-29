package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.feature.split.presentation.NAME_MAX_LENGTH
import io.github.patrikstar.plaza.feature.split.presentation.NameError

/**
 * The "Add member" sheet, and "Invite" for one who is there already. [nameError] appears once the name was edited or Save was
 * attempted, [emailError] only then.
 *
 * @property invitedName the member is in the group, and only the [email] is asked for; `null`: the name is asked for, too.
 */
public data class AddMemberUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val nameError: NameError? = null,
    val nameMaxLength: Int = NAME_MAX_LENGTH,
    val canSave: Boolean = false,
    val invitedName: String? = null,
    val email: String = "",
    val emailError: InviteEmailError? = null,
)

/** Why nobody was invited. */
public enum class InviteEmailError {
    Required,
    InvalidFormat,

    /** Nobody has an account with it. */
    NoAccount,

    /** They are in the group, or invited, already. */
    InGroup,
}

public sealed interface AddMemberIntent {
    public data class NameChanged(val name: String) : AddMemberIntent

    /** Optional for a new member: without it they are only a name. */
    public data class EmailChanged(val email: String) : AddMemberIntent
    public data object SaveClicked : AddMemberIntent
    public data object CloseClicked : AddMemberIntent
}

public sealed interface AddMemberEffect
