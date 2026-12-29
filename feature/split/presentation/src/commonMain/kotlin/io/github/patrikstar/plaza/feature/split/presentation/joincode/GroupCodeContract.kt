package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.presentation.ScreenDialog

/**
 * @property link what the QR code says.
 * @property canTurnOff I own the group.
 */
public data class GroupCodeUiState(
    val isLoading: Boolean = true,
    val groupName: String = "",
    val link: String = "",
    val canTurnOff: Boolean = false,
)

public sealed interface GroupCodeIntent {
    public data object BackClicked : GroupCodeIntent

    /** Asks first: opens [GroupCodeDialog.ConfirmTurnOff]. */
    public data object TurnOffClicked : GroupCodeIntent

    /** Ends every code of the group, not only the one on the screen, and goes back. */
    public data object TurnOffConfirmed : GroupCodeIntent
}

public sealed interface GroupCodeDialog : ScreenDialog.FeatureDialog {
    public data object ConfirmTurnOff : GroupCodeDialog
}

public sealed interface GroupCodeEffect
