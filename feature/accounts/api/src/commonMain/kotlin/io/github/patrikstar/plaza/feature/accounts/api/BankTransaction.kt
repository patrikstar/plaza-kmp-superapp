package io.github.patrikstar.plaza.feature.accounts.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

public data class TransactionId(val value: String)

/**
 * One line of an account's ledger (ADR-029): [amount] is positive for money in, negative for money out, in the
 * account's currency. [occurredAt] is in the device's time zone.
 *
 * @property categoryKey what a card payment bought, as a Budget preset key (`groceries`, …); `null` otherwise.
 * @property cardLast4 the card of a card payment.
 * @property paymentId the payment to another person this line debits or refunds (ADR-030), as Transfers knows it, with
 *   its [status].
 */
public data class BankTransaction(
    val id: TransactionId,
    val accountId: AccountId,
    val amount: Money,
    val kind: TransactionKind,
    val title: String,
    val categoryKey: String?,
    val cardLast4: String?,
    val occurredAt: LocalDateTime,
    val paymentId: String? = null,
    val status: TransactionStatus? = null,
) {
    init {
        require(!amount.isZero) { "A transaction moves money" }
        require(amount.isPositive == kind.isIncoming) { "A $kind can't be $amount" }
    }
}

/** [key] is stored: never renamed once released. */
public enum class TransactionKind(public val key: String, public val isIncoming: Boolean) {
    CardPayment("card_payment", isIncoming = false),
    Income("income", isIncoming = true),

    /** What the first account starts with (ADR-036). */
    WelcomeBonus("welcome_bonus", isIncoming = true),
    TransferIn("transfer_in", isIncoming = true),
    TransferOut("transfer_out", isIncoming = false),

    /** Money sent to another person (ADR-030). */
    PaymentOut("payment_out", isIncoming = false),

    /** Money from another person (ADR-031). */
    PaymentIn("payment_in", isIncoming = true),

    /** A rejected payment coming back. */
    Refund("refund", isIncoming = true),

    /** What savings have earned (ADR-055). */
    Interest("interest", isIncoming = true),

    /** What the bank has lent (ADR-055). */
    LoanPayout("loan_payout", isIncoming = true),

    /** A payment of a loan. */
    LoanPayment("loan_payment", isIncoming = false),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): TransactionKind? = entries.firstOrNull { it.key == key }
    }
}

/** Where the payment of a line is. [key] is stored: never renamed once released. */
public enum class TransactionStatus(public val key: String) {
    /** Taken from the account; the recipient's bank hasn't answered yet. */
    Pending("pending"),
    Completed("completed"),
    Rejected("rejected"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): TransactionStatus? = entries.firstOrNull { it.key == key }
    }
}

/** Which side of the ledger a history shows. */
public enum class TransactionFilter {
    All,
    MoneyIn,
    MoneyOut,
}

/**
 * What a history shows (ADR-029); a transaction has to meet every condition. The default is the whole history.
 *
 * @property cardId only what was paid with this card.
 * @property text a part of the title or of a payment's purpose, in any case, with or without accents; blank for any.
 */
public data class TransactionQuery(
    val filter: TransactionFilter = TransactionFilter.All,
    val text: String = "",
    val period: DayRange? = null,
    val amount: AmountRange? = null,
    val cardId: CardId? = null,
)

/** Whole days in the device's time zone, both included. */
public data class DayRange(val from: LocalDate, val to: LocalDate) {
    init {
        require(from <= to) { "$from is after $to" }
    }
}

/** An amount without its sign, both ends included, in the account's currency; `null` leaves that end open. */
public data class AmountRange(val from: Money?, val to: Money?) {
    init {
        require(from == null || to == null || from <= to) { "$from is more than $to" }
    }
}

/**
 * Where a history page ends: the last transaction's time and id (keyset paging). Opaque to callers: pass the one a page
 * returned to get the next.
 */
public data class TransactionCursor(val occurredAtEpochMillis: Long, val id: String)

/** [next] is `null` on the last page. */
public data class TransactionPage(
    val transactions: List<BankTransaction>,
    val next: TransactionCursor?,
)
