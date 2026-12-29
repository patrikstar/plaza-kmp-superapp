package io.github.patrikstar.plaza.feature.accounts.contract

import kotlinx.serialization.Serializable

/**
 * @property version what to ask after next time, once [hasMore] is `false`; before that, the last transaction's
 *   [TransactionResponse.version].
 * @property accounts all of mine, closed ones too, the oldest first; like [cards], always complete.
 * @property cards closed ones too, in the order of their accounts; those of one account, the oldest first.
 */
@Serializable
public data class AccountChangesResponse(
    val version: Long,
    val accounts: List<AccountResponse>,
    val cards: List<CardResponse>,
    val transactions: List<TransactionResponse>,
    val hasMore: Boolean,
)

/**
 * @property kind one of [AccountKinds]. An app leaves out accounts of a kind it doesn't know.
 * @property closedAt in epoch milliseconds; `null` while it is open. A closed account only has a history.
 * @property rateBasisPoints what [AccountKinds.SAVINGS] earn a year, in hundredths of a percent; `null` for other kinds.
 */
@Serializable
public data class AccountResponse(
    val id: String,
    val kind: String,
    val name: String,
    val iban: String,
    val currency: String,
    val balanceMinor: Long,
    val closedAt: Long? = null,
    val rateBasisPoints: Int? = null,
)

/** Values of [AccountResponse.kind]; credit accounts will be one more (ADR-038). */
public object AccountKinds {
    /** For everyday money, with any number of debit cards, also none. */
    public const val CURRENT: String = "current"

    /** Earns interest every month ([SavingsInterest]). No cards, and only its owner moves money there and back. */
    public const val SAVINGS: String = "savings"

    /** What is owed for a loan. Never sent to the apps: loans have an API of their own (ADR-055). */
    public const val LOAN: String = "loan"
}

/**
 * A plain class: its number must not get into a log through `toString()`.
 *
 * @property name what its owner calls it to tell the cards of an account apart; `null` for a card without a name.
 * @property closedAt in epoch milliseconds; `null` while it is open, also when its account is closed. The history still
 *   says what a closed card paid.
 */
@Serializable
public class CardResponse(
    public val id: String,
    public val accountId: String,
    public val network: String,
    public val number: String,
    public val expiryMonth: Int,
    public val expiryYear: Int,
    public val cvv: String,
    public val holder: String,
    public val isFrozen: Boolean,
    public val name: String? = null,
    public val closedAt: Long? = null,
)

/**
 * A line of an account's ledger as it is now.
 *
 * @property amountMinor negative for money out.
 * @property kind one of [TransactionKinds].
 * @property title the other side: my other account, a person, the bank.
 * @property occurredAt the server's time in epoch milliseconds.
 * @property version when the line last changed: a payment's line changes with its status.
 * @property paymentId the payment a [TransactionKinds.PAYMENT_OUT] or [TransactionKinds.REFUND] line belongs to; whoever
 *   makes payments knows it by this id.
 * @property status one of [TransactionStatuses], for a line with a [paymentId].
 * @property purpose what the payment was for.
 * @property cardId the card of a [TransactionKinds.CARD_PAYMENT], and [categoryKey] what the merchant sells
 *   (`groceries`, …). The bank has them for subscriptions (ADR-052), the app's demo also for shops.
 */
@Serializable
public data class TransactionResponse(
    val id: String,
    val accountId: String,
    val amountMinor: Long,
    val kind: String,
    val title: String,
    val occurredAt: Long,
    val version: Long,
    val paymentId: String? = null,
    val status: String? = null,
    val purpose: String? = null,
    val cardId: String? = null,
    val categoryKey: String? = null,
)

/** Values of [TransactionResponse.status]. */
public object TransactionStatuses {
    /** Taken from the account; the recipient's bank hasn't answered yet. */
    public const val PENDING: String = "pending"
    public const val COMPLETED: String = "completed"
    public const val REJECTED: String = "rejected"
}

/** Values of [TransactionResponse.kind]. */
public object TransactionKinds {
    public const val WELCOME_BONUS: String = "welcome_bonus"
    public const val TRANSFER_IN: String = "transfer_in"
    public const val TRANSFER_OUT: String = "transfer_out"
    public const val PAYMENT_IN: String = "payment_in"
    public const val PAYMENT_OUT: String = "payment_out"

    /** A rejected payment coming back. */
    public const val REFUND: String = "refund"

    /** What savings have earned in a month, or until they were closed. */
    public const val INTEREST: String = "interest"

    /** The money of a loan, which the bank has just given. */
    public const val LOAN_PAYOUT: String = "loan_payout"

    /** A loan paid back, a month or all of it. */
    public const val LOAN_PAYMENT: String = "loan_payment"

    /** Only in the app's demo so far. */
    public const val INCOME: String = "income"
    public const val CARD_PAYMENT: String = "card_payment"
}

/**
 * @property currency one of [AccountsRules.CURRENCIES].
 * @property kind one of [AccountKinds].
 */
@Serializable
public data class OpenAccountRequest(
    val name: String,
    val currency: String,
    val kind: String = AccountKinds.CURRENT,
)

/** One for each currency savings can be opened in. */
@Serializable
public data class SavingsRatesResponse(val rates: List<SavingsRateResponse>)

/** @property rateBasisPoints a year, in hundredths of a percent. */
@Serializable
public data class SavingsRateResponse(val currency: String, val rateBasisPoints: Int)

/**
 * @property accountId the account the card spends from.
 * @property network one of [AccountsRules.CARD_NETWORKS].
 * @property name see [CardResponse.name].
 */
@Serializable
public data class IssueCardRequest(val accountId: String, val network: String, val name: String? = null)

@Serializable
public data class CardFrozenRequest(val isFrozen: Boolean)
