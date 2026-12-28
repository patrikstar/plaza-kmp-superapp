package io.github.patrikstar.plaza.feature.accounts.presentation.card

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.accounts.presentation.CardFace

/**
 * One card. Its number and CVV are masked until the user asks to see them ([isRevealed]); they hide again on their
 * own after a short while, and when the screen is left. [balance] is the account's, formatted.
 */
public data class CardDetailsUiState(
    val isLoading: Boolean = true,
    val face: CardFace? = null,
    val isRevealed: Boolean = false,
    val accountName: String = "",
    val currencyCode: String = "",
    val balance: String = "",
)

public sealed interface CardDetailsIntent {
    /** Shows the number and CVV, or hides them. */
    public data object RevealToggled : CardDetailsIntent

    /** Freezes the card, or unfreezes a frozen one. */
    public data object FreezeToggled : CardDetailsIntent

    public data object HistoryClicked : CardDetailsIntent

    /** Asks first ([CardDetailsDialog]). */
    public data object CloseClicked : CardDetailsIntent

    public data object CloseConfirmed : CardDetailsIntent

    public data object BackClicked : CardDetailsIntent
}

public sealed interface CardDetailsDialog : ScreenDialog.FeatureDialog {
    public data class ConfirmClose(val cardLast4: String) : CardDetailsDialog
}

public sealed interface CardDetailsEffect {
    /** Shown once as a snackbar. */
    public data class FreezeChanged(val isFrozen: Boolean) : CardDetailsEffect
}
