package io.github.patrikstar.plaza.feature.banking.domain

/** Banking's ADR-009 codes. A missing account or card is `CommonErrorCodes.NOT_FOUND`. */
public object BankingErrorCodes {
    /** The source account holds less than the transfer: balances never go negative. */
    public const val INSUFFICIENT_FUNDS: String = "banking.transfer.insufficient_funds"

    /** A transfer needs two different accounts. */
    public const val SAME_ACCOUNT: String = "banking.transfer.same_account"

    /** Converted to the other currency, the amount rounds to nothing. */
    public const val AMOUNT_TOO_SMALL: String = "banking.transfer.amount_too_small"

    /** An amount in another currency than its account's. */
    public const val CURRENCY_MISMATCH: String = "banking.transfer.currency_mismatch"

    /** The transfer's key was already used for a different transfer. */
    public const val IDEMPOTENCY_CONFLICT: String = "banking.transfer.idempotency_conflict"
}
