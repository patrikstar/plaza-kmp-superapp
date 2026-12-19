package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.feature.split.presentation.NAME_MAX_LENGTH
import io.github.patrikstar.plaza.feature.split.presentation.NameError

/** The "Add member" sheet. [nameError] appears once the name was edited or Save was attempted. */
public data class AddMemberUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val nameError: NameError? = null,
    val nameMaxLength: Int = NAME_MAX_LENGTH,
    val canSave: Boolean = false,
)

public sealed interface AddMemberIntent {
    public data class NameChanged(val name: String) : AddMemberIntent
    public data object SaveClicked : AddMemberIntent
    public data object CloseClicked : AddMemberIntent
}

public sealed interface AddMemberEffect
