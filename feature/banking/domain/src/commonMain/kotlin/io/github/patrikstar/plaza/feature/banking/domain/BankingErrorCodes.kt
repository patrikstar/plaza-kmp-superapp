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

    /** A payment's recipient needs a name (ADR-030). */
    public const val RECIPIENT_NAME_REQUIRED: String = "banking.payment.recipient_name_required"

    /** The recipient's account can't take the payment's currency (a UAH payment to a German IBAN). */
    public const val RECIPIENT_CURRENCY: String = "banking.payment.recipient_currency"

    /** The amount needs a one-time code ([PaymentConfirmation]) and none was given, or none was asked for. */
    public const val CODE_REQUIRED: String = "banking.payment.code_required"

    /** A wrong one-time code; after [MAX_CODE_ATTEMPTS] the code is spent: [CODE_EXPIRED]. */
    public const val CODE_INVALID: String = "banking.payment.code_invalid"

    /** The code is too old or spent: ask for a new one. */
    public const val CODE_EXPIRED: String = "banking.payment.code_expired"

    public const val MAX_CODE_ATTEMPTS: Int = 3
}
