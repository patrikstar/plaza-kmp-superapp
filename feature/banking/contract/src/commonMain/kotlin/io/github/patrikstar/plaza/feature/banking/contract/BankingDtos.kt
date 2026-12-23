package io.github.patrikstar.plaza.feature.banking.contract

import kotlinx.serialization.Serializable

/**
 * @property version what to ask after next time, once [hasMore] is `false`; before that, the last transaction's
 *   [TransactionResponse.version].
 * @property accounts all of mine, closed ones too, the oldest first; like [cards] and [recipients], always complete.
 * @property cards in the order of their accounts; those of one account, the oldest first.
 * @property recipients the most recently paid first.
 */
@Serializable
public data class ChangesResponse(
    val version: Long,
    val accounts: List<AccountResponse>,
    val cards: List<CardResponse>,
    val recipients: List<RecipientResponse>,
    val transactions: List<TransactionResponse>,
    val hasMore: Boolean,
)

/**
 * @property kind one of [AccountKinds]. An app leaves out accounts of a kind it doesn't know.
 * @property closedAt in epoch milliseconds; `null` while it is open. A closed account only has a history.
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
)

/** Values of [AccountResponse.kind]; deposits, loans and credit accounts will be more of them (ADR-038). */
public object AccountKinds {
    /** For everyday money, with any number of debit cards, also none. */
    public const val CURRENT: String = "current"
}

/**
 * A plain class: its number must not get into a log through `toString()`.
 *
 * @property name what its owner calls it to tell the cards of an account apart; `null` for a card without a name.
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
)

/** Where money goes: an IBAN without spaces ([KIND_IBAN]) or a card's digits ([KIND_CARD]). */
@Serializable
public data class RecipientAccountDto(val kind: String, val value: String) {
    public companion object {
        public const val KIND_IBAN: String = "iban"
        public const val KIND_CARD: String = "card"
    }
}

@Serializable
public data class RecipientResponse(val name: String, val account: RecipientAccountDto, val lastUsedAt: Long)

/**
 * A line of an account's ledger as it is now.
 *
 * @property amountMinor negative for money out.
 * @property kind one of [TransactionKinds].
 * @property title the other side: my other account, a person, the bank.
 * @property occurredAt the server's time in epoch milliseconds.
 * @property version when the line last changed: a payment's line changes with its status.
 * @property payment what a [TransactionKinds.PAYMENT_OUT] or [TransactionKinds.REFUND] line belongs to.
 * @property cardId the card of a [TransactionKinds.CARD_PAYMENT], and [categoryKey] what the merchant sells
 *   (`groceries`, …). Only the app's demo has them (ADR-040): the bank has no card purchases yet.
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
    val payment: PaymentResponse? = null,
    val cardId: String? = null,
    val categoryKey: String? = null,
)

/** Values of [TransactionResponse.kind]. */
public object TransactionKinds {
    public const val WELCOME_BONUS: String = "welcome_bonus"
    public const val TRANSFER_IN: String = "transfer_in"
    public const val TRANSFER_OUT: String = "transfer_out"
    public const val PAYMENT_IN: String = "payment_in"
    public const val PAYMENT_OUT: String = "payment_out"

    /** A rejected payment coming back. */
    public const val REFUND: String = "refund"

    /** Only in the app's demo so far, like [CARD_PAYMENT]. */
    public const val INCOME: String = "income"
    public const val CARD_PAYMENT: String = "card_payment"
}

/**
 * @property status one of [PaymentStatuses].
 * @property rejection why, when it was rejected: [REJECTION_ACCOUNT_CLOSED].
 * @property settledAt `null` while pending.
 */
@Serializable
public data class PaymentResponse(
    val id: String,
    val recipientName: String,
    val recipient: RecipientAccountDto,
    val amountMinor: Long,
    val status: String,
    val rejection: String? = null,
    val purpose: String? = null,
    val reference: String? = null,
    val sentAt: Long,
    val settledAt: Long? = null,
) {
    public companion object {
        public const val REJECTION_ACCOUNT_CLOSED: String = "account_closed"
    }
}

/** Values of [PaymentResponse.status]. */
public object PaymentStatuses {
    /** Taken from the account; the recipient's bank hasn't answered yet. */
    public const val PENDING: String = "pending"
    public const val COMPLETED: String = "completed"
    public const val REJECTED: String = "rejected"
}

/** @property rate plain decimal text, `48.498`. */
@Serializable
public data class RateResponse(val rate: String)

/** @property currency one of [BankingRules.CURRENCIES]. */
@Serializable
public data class OpenAccountRequest(val name: String, val currency: String)

/**
 * @property accountId the account the card spends from.
 * @property network one of [BankingRules.CARD_NETWORKS].
 * @property name see [CardResponse.name].
 */
@Serializable
public data class IssueCardRequest(val accountId: String, val network: String, val name: String? = null)

@Serializable
public data class CardFrozenRequest(val isFrozen: Boolean)

/**
 * @property amountMinor what leaves the source account, in its currency.
 * @property rate the [RateResponse.rate] the user agreed to; `null` within one currency.
 */
@Serializable
public data class TransferRequest(
    val fromAccountId: String,
    val toAccountId: String,
    val amountMinor: Long,
    val rate: String? = null,
)

/**
 * A plain class: it may carry a one-time code.
 *
 * @property amountMinor in the source account's currency.
 * @property purpose what it is for, for my own history.
 * @property reference what another mini-app pays with it, given back in [PaymentResponse.reference].
 * @property saveRecipient keep the recipient in [ChangesResponse.recipients].
 */
@Serializable
public class PaymentRequest(
    public val fromAccountId: String,
    public val recipientName: String,
    public val recipient: RecipientAccountDto,
    public val amountMinor: Long,
    public val purpose: String? = null,
    public val reference: String? = null,
    public val saveRecipient: Boolean = false,
    public val code: String? = null,
)

@Serializable
public data class PaymentCodeResponse(val codeLength: Int, val expiresInSeconds: Long)
