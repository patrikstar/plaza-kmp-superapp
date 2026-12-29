package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID

/**
 * An account as whoever moves money sees it.
 *
 * @property isCurrent whether it is for everyday money. With any other, like savings, only its owner's own transfers work: nobody
 *   else pays to it, and nothing is paid from it (ADR-055).
 */
data class LedgerAccount(
    val id: UUID,
    val userId: UUID,
    val name: String,
    val currency: Currency,
    val isOpen: Boolean,
    val isCurrent: Boolean,
)

/** An open card of an open [account]. */
class LedgerCard(val id: UUID, val account: LedgerAccount, val isFrozen: Boolean)

/**
 * The money on the accounts (ADR-036, ADR-047); `server:accounts` implements it, and only it reads the tables. Every
 * function works inside a transaction the caller has opened on the server's database, so the money and whatever the caller
 * writes about it are kept together, or not at all.
 */
interface Ledger {
    /** Open or closed. Not a loan: see [findLoan]. */
    fun find(accountId: UUID): LedgerAccount?

    /** The account of a loan, open or closed; its balance is minus what is owed. Only `server:loans` moves money there. */
    fun findLoan(accountId: UUID): LedgerAccount?

    /** The open current account with this IBAN. */
    fun findByIban(iban: String): LedgerAccount?

    /** The open account this card spends from; `null` also when the card is closed. */
    fun findByCard(number: String): LedgerAccount?

    /** `null` also when it is closed, or its account is. */
    fun findCard(cardId: UUID): LedgerCard?

    /** The open current accounts of [userId]: one in a currency (ADR-038). */
    fun openAccounts(userId: UUID): List<LedgerAccount>

    /**
     * Locks everything about the money of [owners] until the transaction ends, so a balance that was checked can't be
     * spent by somebody else meanwhile. Name everyone in one call: they are locked in one order, or two who pay each other
     * at once would wait for one another forever.
     *
     * @return those whose accounts have changed: tell them with [announce].
     */
    fun change(owners: Set<UUID>, block: LedgerWriter.() -> Unit): Set<UUID>

    /** After the transaction: whoever hears of a change must find it. */
    fun announce(owners: Set<UUID>)
}

/** Works inside [Ledger.change] only, and for the accounts of the people it has locked. */
interface LedgerWriter {
    fun balance(account: LedgerAccount): Long

    fun add(account: LedgerAccount, entry: LedgerEntry)

    /** An account for what [LedgerWriter.add] will say is owed. The customer never sees it among the others (ADR-055). */
    fun openLoan(id: UUID, userId: UUID, currency: Currency): LedgerAccount

    /** For good, once nothing is owed. */
    fun closeLoan(account: LedgerAccount)

    /** The line of the payment [paymentId] of [userId] shows its new status. */
    fun settle(userId: UUID, paymentId: UUID, status: EntryStatus)
}

/**
 * A line to write.
 *
 * @property amountMinor negative for money out.
 * @property title the other side: my other account, a person, or what a card paid for.
 * @property payment set for a payment to somebody else and for its refund.
 * @property card set for an [EntryKind.CardPayment].
 */
class LedgerEntry(
    val amountMinor: Long,
    val kind: EntryKind,
    val title: String,
    val payment: EntryPayment? = null,
    val card: EntryCard? = null,
)

/** @property id opaque to the ledger; while [status] is pending, the account can't be closed. */
class EntryPayment(val id: UUID, val status: EntryStatus, val purpose: String?)

/** @property categoryKey what it bought, as one of the Budget's preset keys. */
class EntryCard(val id: UUID, val categoryKey: String)

enum class EntryKind {
    TransferIn,
    TransferOut,
    PaymentIn,
    PaymentOut,
    Refund,
    CardPayment,

    /** What a loan costs, on its own account. */
    Interest,

    /** The money of a loan: to the current account, from the loan's. */
    LoanPayout,

    /** Paying a loan back: from the current account, to the loan's. */
    LoanPayment,
}

enum class EntryStatus { Pending, Completed, Rejected }
