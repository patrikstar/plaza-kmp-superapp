package io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.profile.domain.ProfileErrorCodes

/** Deleting the profile needs the password, which is also the confirmation (ADR-033). It stays out of the state. */
public data class DeleteProfileUiState(
    val passwordError: DeletePasswordError? = null,
    val canSubmit: Boolean = true,
)

/** [code]: the ADR-009 code, of the field or from the server. */
public enum class DeletePasswordError(public val code: String) {
    Required("validation.required"),
    Wrong(ProfileErrorCodes.PASSWORD_WRONG),
}

public sealed interface DeleteProfileIntent {
    public data class PasswordChanged(val password: String) : DeleteProfileIntent
    public data object SubmitClicked : DeleteProfileIntent
    public data object BackClicked : DeleteProfileIntent
}

public sealed interface DeleteProfileEffect

public sealed interface DeleteProfileDialog : ScreenDialog.FeatureDialog {
    /** A purchase or a sale isn't over, and its money is held. */
    public data object MoneyHeld : DeleteProfileDialog

    /** A loan isn't paid back. */
    public data object LoanOpen : DeleteProfileDialog
}
