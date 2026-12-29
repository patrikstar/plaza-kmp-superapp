package io.github.patrikstar.plaza.feature.loans.domain

/** Codes of `AppError` that only loans have; the server's. */
public object LoansErrorCodes {
    /** There is no open current account in the currency. */
    public const val CURRENT_REQUIRED: String = "loans.current_required"

    /** A loan in this currency isn't paid back yet, or an application waits for an answer. */
    public const val ALREADY_OPEN: String = "loans.already_open"

    /** The offer is over, or was answered on another device. */
    public const val OFFER_GONE: String = "loans.offer_gone"

    /** Nothing new is lent while a payment is overdue. */
    public const val OVERDUE: String = "loans.overdue"
    public const val NOT_ENOUGH_MONEY: String = "loans.not_enough_money"

    /** What is owed isn't what the user has agreed to pay any more. */
    public const val AMOUNT_CHANGED: String = "loans.amount_changed"
}
