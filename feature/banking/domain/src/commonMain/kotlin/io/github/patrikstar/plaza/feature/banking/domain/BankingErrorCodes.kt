package io.github.patrikstar.plaza.feature.banking.domain

/** Banking's ADR-009 codes. A missing account or card is `CommonErrorCodes.NOT_FOUND`. */
public object BankingErrorCodes {
    /** The source account holds less than the transfer: balances never go negative. */
    public const val INSUFFICIENT_FUNDS: String = "banking.transfer.insufficient_funds"

    /** A transfer needs two different accounts. */
    public const val SAME_ACCOUNT: String = "banking.transfer.same_account"

    /** Converted to the other currency, the amount rounds to nothing. */
    public const val AMOUNT_TOO_SMALL: String = "banking.transfer.amount_too_small"

    /** The rate isn't the one in the quote any more: nothing moved, ask for a new quote. */
    public const val RATE_CHANGED: String = "banking.transfer.rate_changed"

    /** An amount in another currency than its account's. */
    public const val CURRENCY_MISMATCH: String = "banking.transfer.currency_mismatch"

    /** The transfer's key was already used for a different transfer. */
    public const val IDEMPOTENCY_CONFLICT: String = "banking.transfer.idempotency_conflict"

    /** An account of Plaza by its number, but nobody has it (ADR-036). */
    public const val RECIPIENT_NOT_FOUND: String = "banking.payment.recipient_not_found"

    /** The recipient's account can't take the payment's currency (a UAH payment to a German IBAN). */
    public const val RECIPIENT_CURRENCY: String = "banking.payment.recipient_currency"

    /** The amount needs a one-time code ([PaymentConfirmation]) and none was given, or none was asked for. */
    public const val CODE_REQUIRED: String = "banking.payment.code_required"

    /** A wrong one-time code; it can still be tried again. */
    public const val CODE_INVALID: String = "banking.payment.code_invalid"

    /** The code is too old, tried too often, or made for another payment: ask for a new one. */
    public const val CODE_EXPIRED: String = "banking.payment.code_expired"

    /** There is an account in this currency already. */
    public const val CURRENCY_TAKEN: String = "banking.account.currency_taken"

    /** Only an empty account can be closed. */
    public const val NOT_EMPTY: String = "banking.account.not_empty"

    /** A payment from the account is on its way, so the account can't be closed yet. */
    public const val PAYMENT_PENDING: String = "banking.account.payment_pending"

    /** The bank doesn't know yet who the user is (ADR-037). */
    public const val IDENTITY_REQUIRED: String = "banking.account.identity_required"
}
