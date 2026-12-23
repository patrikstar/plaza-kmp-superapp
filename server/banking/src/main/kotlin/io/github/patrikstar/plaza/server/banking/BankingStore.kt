package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.sum
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/** A person's bank, locked until the transaction ends. Every changed ledger line takes a [nextVersion]. */
internal class Customer(val userId: UUID, private val savedVersion: Long) {
    var version: Long = savedVersion
        private set

    val isChanged: Boolean get() = version != savedVersion

    fun nextVersion(): Long = ++version
}

internal class AccountRecord(
    val id: UUID,
    val userId: UUID,
    val kind: String,
    val name: String,
    val iban: String,
    val currency: Currency,
    val openedAt: Long,
    val closedAt: Long? = null,
) {
    val isOpen: Boolean get() = closedAt == null
}

internal class CardRecord(
    val id: UUID,
    val accountId: UUID,
    val network: String,
    val number: String,
    val expiryMonth: Int,
    val expiryYear: Int,
    val cvv: String,
    val holder: String,
    val isFrozen: Boolean,
    val name: String?,
    val issuedAt: Long,
)

internal data class TransferRecord(
    val id: UUID,
    val fromAccountId: UUID,
    val toAccountId: UUID,
    val debitMinor: Long,
    val creditMinor: Long,
    val rate: String?,
    val occurredAt: Long,
)

internal data class PaymentRecord(
    val id: UUID,
    val userId: UUID,
    val accountId: UUID,
    val recipientName: String,
    val recipient: RecipientNumber,
    val amountMinor: Long,
    val status: String,
    val rejection: String?,
    val purpose: String?,
    val reference: String?,
    val sentAt: Long,
    val settlesAt: Long,
    val settledAt: Long?,
)

internal class LedgerLine(
    val id: UUID,
    val userId: UUID,
    val accountId: UUID,
    val amountMinor: Long,
    val kind: String,
    val title: String,
    val paymentId: UUID?,
    val occurredAt: Long,
    val version: Long,
)

internal class RecipientRecord(val number: RecipientNumber, val name: String, val lastUsedAt: Long)

internal data class PaymentCodeRecord(
    val paymentId: UUID,
    val userId: UUID,
    val accountId: UUID,
    val recipientValue: String,
    val amountMinor: Long,
    val codeHash: String,
    val expiresAt: Long,
    val failedAttempts: Int,
)

internal class BankingStore(private val database: Database) {
    /**
     * Runs [block] as one transaction: if it throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the
     * IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: BankingRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { BankingRecords.block() }
    }
}

/** Works inside a [BankingStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object BankingRecords {

    fun addCustomer(userId: UUID) {
        Customers.insertIgnore {
            it[Customers.userId] = userId
            it[version] = 0
        }
    }

    /** `0` for someone without an account. */
    fun version(userId: UUID): Long =
        Customers.selectAll().where { Customers.userId eq userId }.singleOrNull()?.get(Customers.version) ?: 0

    /**
     * Those of [userIds] who have an account, by user. Always in the same order: two people who pay each other at once
     * would otherwise wait for one another forever.
     */
    fun lockCustomers(userIds: Set<UUID>): Map<UUID, Customer> = userIds.sortedBy(UUID::toString).mapNotNull { id ->
        Customers.selectAll().where { Customers.userId eq id }.forUpdate().singleOrNull()
            ?.let { Customer(id, it[Customers.version]) }
    }.associateBy { it.userId }

    fun saveVersion(customer: Customer) {
        Customers.update({ Customers.userId eq customer.userId }) { it[version] = customer.version }
    }

    fun accounts(userId: UUID): List<AccountRecord> = Accounts.selectAll().where { Accounts.userId eq userId }
        .orderBy(Accounts.openedAt to SortOrder.ASC, Accounts.id to SortOrder.ASC)
        .map { it.toAccount() }

    fun findAccount(id: UUID): AccountRecord? =
        Accounts.selectAll().where { Accounts.id eq id }.singleOrNull()?.toAccount()

    fun findAccountByIban(iban: String): AccountRecord? =
        Accounts.selectAll().where { Accounts.iban eq iban }.singleOrNull()?.toAccount()

    fun findAccountByCard(number: String): AccountRecord? =
        Cards.selectAll().where { Cards.number eq number }.singleOrNull()?.let { findAccount(it[Cards.accountId]) }

    /** `false` if there is an account with this id already, anybody's. */
    fun addAccount(account: AccountRecord): Boolean = Accounts.insertIgnore {
        it[id] = account.id
        it[userId] = account.userId
        it[kind] = account.kind
        it[name] = account.name
        it[iban] = account.iban
        it[currencyCode] = account.currency.code
        it[openedAt] = account.openedAt
    }.insertedCount > 0

    fun closeAccount(id: UUID, closedAt: Long) {
        Accounts.update({ Accounts.id eq id }) { it[Accounts.closedAt] = closedAt }
    }

    /** By account; one without any lines is missing. */
    fun balances(accountIds: Collection<UUID>): Map<UUID, Long> {
        val balance = Lines.amountMinor.sum()
        return Lines.select(Lines.accountId, balance).where { Lines.accountId inList accountIds }
            .groupBy(Lines.accountId)
            .associate { it[Lines.accountId] to (it[balance] ?: 0) }
    }

    /** The oldest first. */
    fun cards(accountIds: Collection<UUID>): List<CardRecord> =
        Cards.selectAll()
            .where { Cards.accountId inList accountIds }
            .orderBy(Cards.issuedAt to SortOrder.ASC, Cards.id to SortOrder.ASC)
            .map { it.toCard() }

    fun findCard(id: UUID): CardRecord? = Cards.selectAll().where { Cards.id eq id }.singleOrNull()?.toCard()

    /** `false` when the id is taken. */
    fun addCard(card: CardRecord): Boolean = Cards.insertIgnore {
        it[id] = card.id
        it[accountId] = card.accountId
        it[network] = card.network
        it[number] = card.number
        it[expiryMonth] = card.expiryMonth
        it[expiryYear] = card.expiryYear
        it[cvv] = card.cvv
        it[holder] = card.holder
        it[isFrozen] = card.isFrozen
        it[name] = card.name
        it[issuedAt] = card.issuedAt
    }.insertedCount > 0

    fun setCardFrozen(id: UUID, isFrozen: Boolean) {
        Cards.update({ Cards.id eq id }) { it[Cards.isFrozen] = isFrozen }
    }

    fun findTransfer(id: UUID): TransferRecord? =
        Transfers.selectAll().where { Transfers.id eq id }.singleOrNull()?.toTransfer()

    fun addTransfer(transfer: TransferRecord) {
        Transfers.insert {
            it[id] = transfer.id
            it[fromAccountId] = transfer.fromAccountId
            it[toAccountId] = transfer.toAccountId
            it[debitMinor] = transfer.debitMinor
            it[creditMinor] = transfer.creditMinor
            it[rate] = transfer.rate
            it[occurredAt] = transfer.occurredAt
        }
    }

    fun findPayment(id: UUID): PaymentRecord? =
        Payments.selectAll().where { Payments.id eq id }.singleOrNull()?.toPayment()

    fun payments(ids: Collection<UUID>): Map<UUID, PaymentRecord> =
        Payments.selectAll().where { Payments.id inList ids }.map { it.toPayment() }.associateBy { it.id }

    fun hasPendingPayment(accountId: UUID): Boolean = Payments.selectAll()
        .where { (Payments.accountId eq accountId) and (Payments.status eq PaymentStatuses.PENDING) }
        .limit(1)
        .any()

    fun duePayments(now: Long): List<PaymentRecord> = Payments.selectAll()
        .where { (Payments.status eq PaymentStatuses.PENDING) and (Payments.settlesAt lessEq now) }
        .orderBy(Payments.settlesAt)
        .map { it.toPayment() }

    fun addPayment(payment: PaymentRecord) {
        Payments.insert {
            it[id] = payment.id
            it[userId] = payment.userId
            it[accountId] = payment.accountId
            it[recipientName] = payment.recipientName
            it[recipientKind] = payment.recipient.kind
            it[recipientValue] = payment.recipient.value
            it[amountMinor] = payment.amountMinor
            it[status] = payment.status
            it[rejection] = payment.rejection
            it[purpose] = payment.purpose
            it[reference] = payment.reference
            it[sentAt] = payment.sentAt
            it[settlesAt] = payment.settlesAt
            it[settledAt] = payment.settledAt
        }
    }

    /** Also gives the payment's line [lineVersion]: it changed with the status. */
    fun settle(payment: PaymentRecord, lineVersion: Long) {
        Payments.update({ Payments.id eq payment.id }) {
            it[status] = payment.status
            it[rejection] = payment.rejection
            it[settledAt] = payment.settledAt
        }
        Lines.update({ Lines.paymentId eq payment.id }) { it[version] = lineVersion }
    }

    fun addLine(line: LedgerLine) {
        Lines.insert {
            it[id] = line.id
            it[userId] = line.userId
            it[accountId] = line.accountId
            it[amountMinor] = line.amountMinor
            it[kind] = line.kind
            it[title] = line.title
            it[paymentId] = line.paymentId
            it[occurredAt] = line.occurredAt
            it[version] = line.version
        }
    }

    /** Changed after [version], in the order they changed. */
    fun linesAfter(userId: UUID, version: Long, limit: Int): List<LedgerLine> = Lines.selectAll()
        .where { (Lines.userId eq userId) and (Lines.version greater version) }
        .orderBy(Lines.version, SortOrder.ASC)
        .limit(limit)
        .map { it.toLine() }

    fun recipients(userId: UUID): List<RecipientRecord> = Recipients.selectAll().where { Recipients.userId eq userId }
        .orderBy(Recipients.lastUsedAt, SortOrder.DESC)
        .map {
            RecipientRecord(
                number = RecipientNumber(it[Recipients.accountKind], it[Recipients.accountValue]),
                name = it[Recipients.name],
                lastUsedAt = it[Recipients.lastUsedAt],
            )
        }

    /** Paying the same account again renames the recipient and moves it to the top. */
    fun putRecipient(userId: UUID, recipient: RecipientRecord) {
        Recipients.upsert {
            it[Recipients.userId] = userId
            it[accountKind] = recipient.number.kind
            it[accountValue] = recipient.number.value
            it[name] = recipient.name
            it[lastUsedAt] = recipient.lastUsedAt
        }
    }

    fun findCode(paymentId: UUID): PaymentCodeRecord? =
        Codes.selectAll().where { Codes.paymentId eq paymentId }.singleOrNull()?.toCode()

    fun putCode(code: PaymentCodeRecord) {
        Codes.upsert {
            it[paymentId] = code.paymentId
            it[userId] = code.userId
            it[accountId] = code.accountId
            it[recipientValue] = code.recipientValue
            it[amountMinor] = code.amountMinor
            it[codeHash] = code.codeHash
            it[expiresAt] = code.expiresAt
            it[failedAttempts] = code.failedAttempts
        }
    }

    fun deleteCode(paymentId: UUID) {
        Codes.deleteWhere { Codes.paymentId eq paymentId }
    }

    private fun ResultRow.toAccount() = AccountRecord(
        id = this[Accounts.id],
        userId = this[Accounts.userId],
        kind = this[Accounts.kind],
        name = this[Accounts.name],
        iban = this[Accounts.iban],
        currency = bankCurrency(this[Accounts.currencyCode]),
        openedAt = this[Accounts.openedAt],
        closedAt = this[Accounts.closedAt],
    )

    private fun ResultRow.toCard() = CardRecord(
        id = this[Cards.id],
        accountId = this[Cards.accountId],
        network = this[Cards.network],
        number = this[Cards.number],
        expiryMonth = this[Cards.expiryMonth],
        expiryYear = this[Cards.expiryYear],
        cvv = this[Cards.cvv],
        holder = this[Cards.holder],
        isFrozen = this[Cards.isFrozen],
        name = this[Cards.name],
        issuedAt = this[Cards.issuedAt],
    )

    private fun ResultRow.toTransfer() = TransferRecord(
        id = this[Transfers.id],
        fromAccountId = this[Transfers.fromAccountId],
        toAccountId = this[Transfers.toAccountId],
        debitMinor = this[Transfers.debitMinor],
        creditMinor = this[Transfers.creditMinor],
        rate = this[Transfers.rate],
        occurredAt = this[Transfers.occurredAt],
    )

    private fun ResultRow.toPayment() = PaymentRecord(
        id = this[Payments.id],
        userId = this[Payments.userId],
        accountId = this[Payments.accountId],
        recipientName = this[Payments.recipientName],
        recipient = RecipientNumber(this[Payments.recipientKind], this[Payments.recipientValue]),
        amountMinor = this[Payments.amountMinor],
        status = this[Payments.status],
        rejection = this[Payments.rejection],
        purpose = this[Payments.purpose],
        reference = this[Payments.reference],
        sentAt = this[Payments.sentAt],
        settlesAt = this[Payments.settlesAt],
        settledAt = this[Payments.settledAt],
    )

    private fun ResultRow.toLine() = LedgerLine(
        id = this[Lines.id],
        userId = this[Lines.userId],
        accountId = this[Lines.accountId],
        amountMinor = this[Lines.amountMinor],
        kind = this[Lines.kind],
        title = this[Lines.title],
        paymentId = this[Lines.paymentId],
        occurredAt = this[Lines.occurredAt],
        version = this[Lines.version],
    )

    private fun ResultRow.toCode() = PaymentCodeRecord(
        paymentId = this[Codes.paymentId],
        userId = this[Codes.userId],
        accountId = this[Codes.accountId],
        recipientValue = this[Codes.recipientValue],
        amountMinor = this[Codes.amountMinor],
        codeHash = this[Codes.codeHash],
        expiresAt = this[Codes.expiresAt],
        failedAttempts = this[Codes.failedAttempts],
    )
}

private object Customers : Table("banking_customer") {
    val userId = javaUUID("user_id")
    val version = long("version")
}

private object Accounts : Table("banking_account") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val kind = text("kind")
    val name = text("name")
    val iban = text("iban")
    val currencyCode = text("currency_code")
    val openedAt = long("opened_at")
    val closedAt = long("closed_at").nullable()
}

private object Cards : Table("banking_card") {
    val id = javaUUID("id")
    val accountId = javaUUID("account_id")
    val network = text("network")
    val number = text("number")
    val expiryMonth = integer("expiry_month")
    val expiryYear = integer("expiry_year")
    val cvv = text("cvv")
    val holder = text("holder")
    val isFrozen = bool("is_frozen")
    val name = text("name").nullable()
    val issuedAt = long("issued_at")
}

private object Transfers : Table("banking_transfer") {
    val id = javaUUID("id")
    val fromAccountId = javaUUID("from_account_id")
    val toAccountId = javaUUID("to_account_id")
    val debitMinor = long("debit_minor")
    val creditMinor = long("credit_minor")
    val rate = text("rate").nullable()
    val occurredAt = long("occurred_at")
}

private object Payments : Table("banking_payment") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val recipientName = text("recipient_name")
    val recipientKind = text("recipient_kind")
    val recipientValue = text("recipient_value")
    val amountMinor = long("amount_minor")
    val status = text("status")
    val rejection = text("rejection").nullable()
    val purpose = text("purpose").nullable()
    val reference = text("reference").nullable()
    val sentAt = long("sent_at")
    val settlesAt = long("settles_at")
    val settledAt = long("settled_at").nullable()
}

private object Lines : Table("banking_transaction") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val amountMinor = long("amount_minor")
    val kind = text("kind")
    val title = text("title")
    val paymentId = javaUUID("payment_id").nullable()
    val occurredAt = long("occurred_at")
    val version = long("version")
}

private object Recipients : Table("banking_recipient") {
    val userId = javaUUID("user_id")
    val accountKind = text("account_kind")
    val accountValue = text("account_value")
    val name = text("name")
    val lastUsedAt = long("last_used_at")

    // Tells `upsert` what a repeated payment replaces.
    override val primaryKey = PrimaryKey(userId, accountKind, accountValue)
}

private object Codes : Table("banking_payment_code") {
    val paymentId = javaUUID("payment_id")
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val recipientValue = text("recipient_value")
    val amountMinor = long("amount_minor")
    val codeHash = text("code_hash")
    val expiresAt = long("expires_at")
    val failedAttempts = integer("failed_attempts")

    // Tells `upsert` that a new code replaces the old one.
    override val primaryKey = PrimaryKey(paymentId)
}
