package io.github.patrikstar.plaza.feature.applock.presentation.offer

/** Nothing on the screen changes. */
public data object LockOfferUiState

public sealed interface LockOfferIntent {
    public data object CreatePinClicked : LockOfferIntent

    /** "Later", or Back. */
    public data object LaterClicked : LockOfferIntent
}

public sealed interface LockOfferEffect
