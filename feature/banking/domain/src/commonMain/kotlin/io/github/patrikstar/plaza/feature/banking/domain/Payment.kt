package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDateTime

public data class PaymentId(val value: String)

/**
 * A payment to another person (ADR-030). Taken from the account when sent ([PaymentStatus.Pending]); the recipient's
 * bank then completes it or rejects it, and a rejected payment is refunded to the account.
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
    ;

    public companion object {
        public fun byKey(key: String): PaymentRejection? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A payment to send. [key] is its idempotency key, made once per send screen, and becomes its [PaymentId].
 *
 * @property reference opaque to Banking: what another mini-app pays with it (a Split debt), told back when the payment
 *   completes (ADR-030); `null` for a plain payment.
 * @property saveRecipient keep [recipientName] and [recipientAccount] for next time.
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
    val code: String? = null,
)

/** The one-time code a large payment needs (ADR-030). [demoCode] is shown on screen: no SMS is sent. */
public data class PaymentCode(
    val length: Int,
    val demoCode: String,
)

/**
 * Which payments need a one-time code: from [UAH_THRESHOLD] or [EUR_THRESHOLD] up; in any other currency, all of them.
 * The repository checks it too, so a screen can't skip it.
 */
public object PaymentConfirmation {
    public val UAH_THRESHOLD: Money = Money(10_000_00, Currency.UAH)
    public val EUR_THRESHOLD: Money = Money(250_00, Currency.EUR)

    public fun needsCode(amount: Money): Boolean = when (amount.currency) {
        Currency.UAH -> amount >= UAH_THRESHOLD
        Currency.EUR -> amount >= EUR_THRESHOLD
        else -> true
    }
}
