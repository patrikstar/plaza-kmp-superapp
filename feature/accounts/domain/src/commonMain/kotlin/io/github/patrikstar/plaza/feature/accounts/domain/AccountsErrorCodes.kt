package io.github.patrikstar.plaza.feature.accounts.domain

/** The ADR-009 codes of accounts and cards. A missing account or card is `CommonErrorCodes.NOT_FOUND`. */
public object AccountsErrorCodes {
    /** An amount in another currency than its account's. */
    public const val CURRENCY_MISMATCH: String = "accounts.currency_mismatch"

    /** There is an account in this currency already. */
    public const val CURRENCY_TAKEN: String = "accounts.currency_taken"

    /** Only an empty account can be closed. */
    public const val NOT_EMPTY: String = "accounts.not_empty"

    /** A payment from the account is on its way, so the account can't be closed yet. */
    public const val PAYMENT_PENDING: String = "accounts.payment_pending"

    /** The bank doesn't know yet who the user is (ADR-037). */
    public const val IDENTITY_REQUIRED: String = "accounts.identity_required"
}
