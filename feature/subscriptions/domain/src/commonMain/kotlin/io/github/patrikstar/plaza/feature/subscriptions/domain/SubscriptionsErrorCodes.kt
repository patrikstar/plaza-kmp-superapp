package io.github.patrikstar.plaza.feature.subscriptions.domain

/** Codes of `AppError` that only subscriptions have; the server's. */
public object SubscriptionsErrorCodes {
    /** Its account is closed, or it is in another currency. */
    public const val CARD_UNUSABLE: String = "subscriptions.card_unusable"
}
