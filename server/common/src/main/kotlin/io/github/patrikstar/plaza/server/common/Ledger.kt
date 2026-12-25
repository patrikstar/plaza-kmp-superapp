package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID

/** An account as whoever moves money sees it. */
data class LedgerAccount(
    val id: UUID,
    val userId: UUID,
    val name: String,
    val currency: Currency,
    val isOpen: Boolean,
)

/**
 * The money on the accounts (ADR-036, ADR-047); `server:accounts` implements it, and only it reads the tables. Every
 * function works inside a transaction the caller has opened on the server's database, so the money and whatever the caller
 * writes about it are kept together, or not at all.
 */
interface Ledger {
    /** Open or closed. */
    fun find(accountId: UUID): LedgerAccount?

    /** The open account with this IBAN. */
    fun findByIban(iban: String): LedgerAccount?

    /** The open account this card spends from. */
    fun findByCard(number: String): LedgerAccount?

    /** The open accounts of [userId]: one in a currency (ADR-038). */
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

    /** The line of the payment [paymentId] of [userId] shows its new status. */
    fun settle(userId: UUID, paymentId: UUID, status: EntryStatus)
}

/**
 * A line to write.
 *
 * @property amountMinor negative for money out.
 * @property title the other side: my other account, or a person.
 * @property payment set for a payment to somebody else and for its refund.
 */
class LedgerEntry(
    val amountMinor: Long,
    val kind: EntryKind,
    val title: String,
    val payment: EntryPayment? = null,
)

/** @property id opaque to the ledger; while [status] is pending, the account can't be closed. */
class EntryPayment(val id: UUID, val status: EntryStatus, val purpose: String?)

enum class EntryKind { TransferIn, TransferOut, PaymentIn, PaymentOut, Refund }

enum class EntryStatus { Pending, Completed, Rejected }
