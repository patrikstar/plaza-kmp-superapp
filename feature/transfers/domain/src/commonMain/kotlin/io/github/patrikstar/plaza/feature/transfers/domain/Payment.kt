package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDateTime

public data class PaymentId(val value: String)

/**
 * A payment to another person (ADR-030). To an account of Plaza it arrives at once. Another bank takes its time
 * ([PaymentStatus.Pending]), then completes it or rejects it, and a rejected payment is refunded to the account. One that
 * [isHeld] waits for a purchase to be over instead (ADR-050).
 *
 * @property purpose what it is for, shown in the history (`Split · Weekend in Lviv`); `null` for none.
 * @property sentAt and [settledAt] in the device's time zone; [settledAt] is `null` while pending.
 */
public data class Payment(
    val id: PaymentId,
    val accountId: AccountId,
    val recipientName: String,
    val recipientAccount: RecipientAccount,
    val amount: Money,
    val status: PaymentStatus,
    val rejection: PaymentRejection?,
    val purpose: String?,
    val sentAt: LocalDateTime,
    val settledAt: LocalDateTime?,
) {
    init {
        require(amount.isPositive) { "A payment moves a positive amount, was $amount" }
        require((status == PaymentStatus.Rejected) == (rejection != null)) { "Only a rejected payment has a reason" }
        require((status == PaymentStatus.Pending) == (settledAt == null)) { "Only a pending payment isn't settled" }
    }

    /** Whether the money waits between me and another user of Plaza, who would have it at once otherwise. */
    val isHeld: Boolean get() = status == PaymentStatus.Pending && recipientAccount is RecipientAccount.Person
}

/** [key] is stored: never renamed once released. */
public enum class PaymentStatus(public val key: String) {
    Pending("pending"),
    Completed("completed"),
    Rejected("rejected"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): PaymentStatus? = entries.firstOrNull { it.key == key }
    }
}

/** Why the recipient's bank rejected a payment. [key] is stored: never renamed once released. */
public enum class PaymentRejection(public val key: String) {
    /** The account or card was closed: nobody can receive there. */
    AccountClosed("account_closed"),

    /** The money was held, and what it was for didn't happen. */
    Returned("returned"),
    ;

    public companion object {
        public fun byKey(key: String): PaymentRejection? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A payment to send. [key] is its idempotency key, made once per send screen, and becomes its [PaymentId].
 *
 * @property reference opaque to Transfers: what another mini-app pays with it (a Split debt), told back when the payment
 *   completes (ADR-030); `null` for a plain payment.
 * @property saveRecipient keep [recipientName] and [recipientAccount] for next time.
 * @property requestId the `TransferId` of the request for money it pays; `null` for none.
 * @property heldFor what a user of Plaza sells me, by its id: the money is held until the purchase is over; `null` for none.
 * @property heldTerms how the purchase changes hands, which only its seller's side understands (ADR-051).
 * @property code the one-time code, when [PaymentConfirmation.needsCode] says the amount needs one.
 */
public data class PaymentRequest(
    val key: TransferKey,
    val from: AccountId,
    val recipientName: String,
    val recipientAccount: RecipientAccount,
    val amount: Money,
    val purpose: String? = null,
    val reference: String? = null,
    val saveRecipient: Boolean = false,
    val requestId: String? = null,
    val heldFor: String? = null,
    val heldTerms: String? = null,
    val code: String? = null,
)

/** The one-time code a large payment needs (ADR-030) is on its way to my email: [length] digits. */
public data class PaymentCode(val length: Int)

/**
 * Which payments need a one-time code: from [UAH_THRESHOLD], [EUR_THRESHOLD] or [USD_THRESHOLD] up; in any other
 * currency, all of them. For the screens: it's the server that insists on a code.
 */
public object PaymentConfirmation {
    public val UAH_THRESHOLD: Money = Money(10_000_00, Currency.UAH)
    public val EUR_THRESHOLD: Money = Money(250_00, Currency.EUR)
    public val USD_THRESHOLD: Money = Money(250_00, Currency.USD)

    public fun needsCode(amount: Money): Boolean = when (amount.currency) {
        Currency.UAH -> amount >= UAH_THRESHOLD
        Currency.EUR -> amount >= EUR_THRESHOLD
        Currency.USD -> amount >= USD_THRESHOLD
        else -> true
    }
}
