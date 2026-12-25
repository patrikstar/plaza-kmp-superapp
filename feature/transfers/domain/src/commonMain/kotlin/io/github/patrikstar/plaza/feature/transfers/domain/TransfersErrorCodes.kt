package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.feature.transfers.api.TransferCards

/** The ADR-009 codes of transfers. A missing account, person or request is `CommonErrorCodes.NOT_FOUND`. */
public object TransfersErrorCodes {
    /** The source account holds less than the transfer: balances never go negative. */
    public const val INSUFFICIENT_FUNDS: String = "transfers.insufficient_funds"

    /** A transfer needs two different accounts. */
    public const val SAME_ACCOUNT: String = "transfers.same_account"

    /** Converted to the other currency, the amount rounds to nothing. */
    public const val AMOUNT_TOO_SMALL: String = "transfers.amount_too_small"

    /** The rate isn't the one in the quote any more: nothing moved, ask for a new quote. */
    public const val RATE_CHANGED: String = "transfers.rate_changed"

    /** An amount in another currency than its account's. */
    public const val CURRENCY_MISMATCH: String = "transfers.currency_mismatch"

    /** The transfer's key was already used for a different transfer. */
    public const val IDEMPOTENCY_CONFLICT: String = "transfers.idempotency_conflict"

    /** An account of Plaza by its number, but nobody has it (ADR-036). */
    public const val RECIPIENT_NOT_FOUND: String = "transfers.recipient_not_found"

    /** The recipient's account can't take the payment's currency, or the person has none in it. */
    public const val RECIPIENT_CURRENCY: String = "transfers.recipient_currency"

    /** The amount needs a one-time code ([PaymentConfirmation]) and none was given, or none was asked for. */
    public const val CODE_REQUIRED: String = "transfers.code_required"

    /** A wrong one-time code; it can still be tried again. */
    public const val CODE_INVALID: String = "transfers.code_invalid"

    /** The code is too old, tried too often, or made for another payment: ask for a new one. */
    public const val CODE_EXPIRED: String = "transfers.code_expired"

    /** The request for money was paid, declined or cancelled meanwhile. */
    public const val REQUEST_CLOSED: String = TransferCards.REQUEST_CLOSED

    /** What the money would be held for can't be had any more, or not for this amount. */
    public const val HOLD_REFUSED: String = "transfers.hold_refused"
}
