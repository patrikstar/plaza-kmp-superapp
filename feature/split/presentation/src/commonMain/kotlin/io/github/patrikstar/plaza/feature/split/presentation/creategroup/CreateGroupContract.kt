package io.github.patrikstar.plaza.feature.split.presentation.creategroup

import io.github.patrikstar.plaza.feature.split.presentation.NAME_MAX_LENGTH
import io.github.patrikstar.plaza.feature.split.presentation.NameError

/**
 * The "New group" sheet. I join the group automatically, so [memberNames] are the others; they can also be added
 * later from the group screen. [nameError] appears once the name was edited or Save was attempted.
 */
public data class CreateGroupUiState(
    val name: String = "",
    val nameError: NameError? = null,
    val nameMaxLength: Int = NAME_MAX_LENGTH,
    val currencyCodes: List<String> = emptyList(),
    val selectedCurrencyCode: String = "",
    val memberNames: List<String> = emptyList(),
    /** For the member name being typed; checked when it is added. */
    val memberNameError: NameError? = null,
    val canSave: Boolean = false,
)

public sealed interface CreateGroupIntent {
    public data class NameChanged(val name: String) : CreateGroupIntent
    public data class CurrencySelected(val code: String) : CreateGroupIntent

    /** The UI clears its member field only when [CreateGroupUiState.memberNameError] stays `null`. */
    public data class MemberAdded(val name: String) : CreateGroupIntent
    public data class MemberRemoved(val index: Int) : CreateGroupIntent
    public data object SaveClicked : CreateGroupIntent
    public data object CloseClicked : CreateGroupIntent
}

public sealed interface CreateGroupEffect
