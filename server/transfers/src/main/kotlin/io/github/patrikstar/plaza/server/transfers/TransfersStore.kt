package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/** Someone's transfers, locked until the transaction ends. Everything that changed takes a [nextVersion]. */
internal class Person(val userId: UUID, private val savedVersion: Long) {
    var version: Long = savedVersion
        private set

    val isChanged: Boolean get() = version != savedVersion

    fun nextVersion(): Long = ++version
}

internal class OwnTransferRecord(
    val id: UUID,
    val fromAccountId: UUID,
    val toAccountId: UUID,
    val debitMinor: Long,
    val creditMinor: Long,
    val rate: String?,
    val occurredAt: Long,
)

/**
 * @property requestId the request for money it paid.
 * @property heldFor what it buys, while pending: the money waits for `HeldPayments.end`.
 * @property heldTerms how it changes hands, opaque.
 * @property settlesAt when another bank answers; `null` for a held one.
 */
internal data class PaymentRecord(
    val id: UUID,
    val userId: UUID,
    val accountId: UUID,
    val recipientName: String,
    val recipient: RecipientNumber,
    val amount: Money,
    val status: String,
    val rejection: String?,
    val purpose: String?,
    val reference: String?,
    val requestId: UUID?,
    val heldFor: UUID?,
    val heldTerms: String?,
    val sentAt: Long,
    val settlesAt: Long?,
    val settledAt: Long?,
    val version: Long,
)

/** Money between two users, see `PersonTransferResponse`. */
internal data class SharedTransferRecord(
    val id: UUID,
    val kind: String,
    val payerId: UUID,
    val receiverId: UUID,
    val amount: Money,
    val status: String,
    val createdAt: Long,
    val payerVersion: Long,
    val receiverVersion: Long,
) {
    fun versionFor(userId: UUID): Long = if (userId == payerId) payerVersion else receiverVersion
}

/** Tells the rest of the server that [authorId] has sent or asked for money. */
internal class TransferEvent(val transferId: UUID, val authorId: UUID, val otherId: UUID, val createdAt: Long)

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

internal class TransfersStore(private val database: Database) {
    /**
     * Runs [block] as one transaction, together with what it does through the `Ledger`: if it throws, nothing is kept.
     * JDBC blocks its thread, so it runs on the IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: TransfersRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { TransfersRecords.block() }
    }
}

/** Works inside a [TransfersStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object TransfersRecords {

    /** `0` for someone who never sent, received or asked for money. */
    fun version(userId: UUID): Long =
        People.selectAll().where { People.userId eq userId }.singleOrNull()?.get(People.version) ?: 0

    /** Always in the same order: two people who pay each other at once would otherwise wait for one another forever. */
    fun lockPeople(userIds: Set<UUID>): Map<UUID, Person> = userIds.sortedBy(UUID::toString).associateWith { id ->
        People.insertIgnore {
            it[userId] = id
            it[version] = 0
        }
        Person(id, People.selectAll().where { People.userId eq id }.forUpdate().single()[People.version])
    }

    fun saveVersion(person: Person) {
        People.update({ People.userId eq person.userId }) { it[version] = person.version }
    }

    fun findOwnTransfer(id: UUID): OwnTransferRecord? =
        OwnTransfers.selectAll().where { OwnTransfers.id eq id }.singleOrNull()?.toOwnTransfer()

    fun addOwnTransfer(transfer: OwnTransferRecord) {
        OwnTransfers.insert {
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

    /** Of [userId], changed after [version], in the order they changed. */
    fun paymentsAfter(userId: UUID, version: Long, limit: Int): List<PaymentRecord> = Payments.selectAll()
        .where { (Payments.userId eq userId) and (Payments.version greater version) }
        .orderBy(Payments.version, SortOrder.ASC)
        .limit(limit)
        .map { it.toPayment() }

    /** Whose bank answers by [now]; a held payment waits for no bank. */
    fun duePayments(now: Long): List<PaymentRecord> = Payments.selectAll()
        .where { (Payments.status eq PaymentStatuses.PENDING) and (Payments.settlesAt lessEq now) }
        .orderBy(Payments.settlesAt)
        .map { it.toPayment() }

    /** The currencies of what is held from [userId] or for them. */
    fun heldCurrencies(userId: UUID): Set<String> = Payments.select(Payments.currencyCode)
        .where { (Payments.status eq PaymentStatuses.PENDING) and Payments.heldFor.isNotNull() }
        .andWhere { (Payments.userId eq userId) or (Payments.recipientValue eq userId.toString()) }
        .mapTo(mutableSetOf()) { it[Payments.currencyCode] }

    fun addPayment(payment: PaymentRecord) {
        Payments.insert {
            it[id] = payment.id
            it[userId] = payment.userId
            it[accountId] = payment.accountId
            it[recipientName] = payment.recipientName
            it[recipientKind] = payment.recipient.kind
            it[recipientValue] = payment.recipient.value
            it[amountMinor] = payment.amount.amountMinor
            it[currencyCode] = payment.amount.currency.code
            it[status] = payment.status
            it[rejection] = payment.rejection
            it[purpose] = payment.purpose
            it[reference] = payment.reference
            it[requestId] = payment.requestId
            it[heldFor] = payment.heldFor
            it[heldTerms] = payment.heldTerms
            it[sentAt] = payment.sentAt
            it[settlesAt] = payment.settlesAt
            it[settledAt] = payment.settledAt
            it[version] = payment.version
        }
    }

    fun settle(payment: PaymentRecord) {
        Payments.update({ Payments.id eq payment.id }) {
            it[status] = payment.status
            it[rejection] = payment.rejection
            it[settledAt] = payment.settledAt
            it[version] = payment.version
        }
    }

    fun findShared(id: UUID): SharedTransferRecord? =
        SharedTransfers.selectAll().where { SharedTransfers.id eq id }.singleOrNull()?.toShared()

    /** Paid by [userId] or to them, changed for them after [version], in the order they changed. */
    fun sharedAfter(userId: UUID, version: Long, limit: Int): List<SharedTransferRecord> {
        val paid = SharedTransfers.selectAll()
            .where { (SharedTransfers.payerId eq userId) and (SharedTransfers.payerVersion greater version) }
            .orderBy(SharedTransfers.payerVersion, SortOrder.ASC)
            .limit(limit)
            .map { it.toShared() }
        val received = SharedTransfers.selectAll()
            .where { (SharedTransfers.receiverId eq userId) and (SharedTransfers.receiverVersion greater version) }
            .orderBy(SharedTransfers.receiverVersion, SortOrder.ASC)
            .limit(limit)
            .map { it.toShared() }
        return (paid + received).sortedBy { it.versionFor(userId) }.take(limit)
    }

    /** `false` when the id is taken. */
    fun addShared(transfer: SharedTransferRecord): Boolean = SharedTransfers.insertIgnore {
        it[id] = transfer.id
        it[kind] = transfer.kind
        it[payerId] = transfer.payerId
        it[receiverId] = transfer.receiverId
        it[amountMinor] = transfer.amount.amountMinor
        it[currencyCode] = transfer.amount.currency.code
        it[status] = transfer.status
        it[createdAt] = transfer.createdAt
        it[payerVersion] = transfer.payerVersion
        it[receiverVersion] = transfer.receiverVersion
    }.insertedCount > 0

    fun updateShared(transfer: SharedTransferRecord) {
        SharedTransfers.update({ SharedTransfers.id eq transfer.id }) {
            it[status] = transfer.status
            it[payerVersion] = transfer.payerVersion
            it[receiverVersion] = transfer.receiverVersion
        }
    }

    /** The oldest first. */
    fun events(limit: Int): List<TransferEvent> = Events.selectAll()
        .orderBy(Events.createdAt, SortOrder.ASC)
        .limit(limit)
        .map { TransferEvent(it[Events.transferId], it[Events.authorId], it[Events.otherId], it[Events.createdAt]) }

    fun addEvent(event: TransferEvent) {
        Events.insert {
            it[transferId] = event.transferId
            it[authorId] = event.authorId
            it[otherId] = event.otherId
            it[createdAt] = event.createdAt
        }
    }

    fun deleteEvent(transferId: UUID) {
        Events.deleteWhere { Events.transferId eq transferId }
    }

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

    private fun ResultRow.toOwnTransfer() = OwnTransferRecord(
        id = this[OwnTransfers.id],
        fromAccountId = this[OwnTransfers.fromAccountId],
        toAccountId = this[OwnTransfers.toAccountId],
        debitMinor = this[OwnTransfers.debitMinor],
        creditMinor = this[OwnTransfers.creditMinor],
        rate = this[OwnTransfers.rate],
        occurredAt = this[OwnTransfers.occurredAt],
    )

    private fun ResultRow.toPayment() = PaymentRecord(
        id = this[Payments.id],
        userId = this[Payments.userId],
        accountId = this[Payments.accountId],
        recipientName = this[Payments.recipientName],
        recipient = RecipientNumber(this[Payments.recipientKind], this[Payments.recipientValue]),
        amount = Money(this[Payments.amountMinor], bankCurrency(this[Payments.currencyCode])),
        status = this[Payments.status],
        rejection = this[Payments.rejection],
        purpose = this[Payments.purpose],
        reference = this[Payments.reference],
        requestId = this[Payments.requestId],
        heldFor = this[Payments.heldFor],
        heldTerms = this[Payments.heldTerms],
        sentAt = this[Payments.sentAt],
        settlesAt = this[Payments.settlesAt],
        settledAt = this[Payments.settledAt],
        version = this[Payments.version],
    )

    private fun ResultRow.toShared() = SharedTransferRecord(
        id = this[SharedTransfers.id],
        kind = this[SharedTransfers.kind],
        payerId = this[SharedTransfers.payerId],
        receiverId = this[SharedTransfers.receiverId],
        amount = Money(this[SharedTransfers.amountMinor], bankCurrency(this[SharedTransfers.currencyCode])),
        status = this[SharedTransfers.status],
        createdAt = this[SharedTransfers.createdAt],
        payerVersion = this[SharedTransfers.payerVersion],
        receiverVersion = this[SharedTransfers.receiverVersion],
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

private object People : Table("transfers_person") {
    val userId = javaUUID("user_id")
    val version = long("version")
}

private object OwnTransfers : Table("transfers_own") {
    val id = javaUUID("id")
    val fromAccountId = javaUUID("from_account_id")
    val toAccountId = javaUUID("to_account_id")
    val debitMinor = long("debit_minor")
    val creditMinor = long("credit_minor")
    val rate = text("rate").nullable()
    val occurredAt = long("occurred_at")
}

private object Payments : Table("transfers_payment") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val recipientName = text("recipient_name")
    val recipientKind = text("recipient_kind")
    val recipientValue = text("recipient_value")
    val amountMinor = long("amount_minor")
    val currencyCode = text("currency_code")
    val status = text("status")
    val rejection = text("rejection").nullable()
    val purpose = text("purpose").nullable()
    val reference = text("reference").nullable()
    val requestId = javaUUID("request_id").nullable()
    val heldFor = javaUUID("held_for").nullable()
    val heldTerms = text("held_terms").nullable()
    val sentAt = long("sent_at")
    val settlesAt = long("settles_at").nullable()
    val settledAt = long("settled_at").nullable()
    val version = long("version")
}

private object SharedTransfers : Table("transfers_shared") {
    val id = javaUUID("id")
    val kind = text("kind")
    val payerId = javaUUID("payer_id")
    val receiverId = javaUUID("receiver_id")
    val amountMinor = long("amount_minor")
    val currencyCode = text("currency_code")
    val status = text("status")
    val createdAt = long("created_at")
    val payerVersion = long("payer_version")
    val receiverVersion = long("receiver_version")
}

private object Events : Table("transfers_event") {
    val transferId = javaUUID("transfer_id")
    val authorId = javaUUID("author_id")
    val otherId = javaUUID("other_id")
    val createdAt = long("created_at")
}

private object Recipients : Table("transfers_recipient") {
    val userId = javaUUID("user_id")
    val accountKind = text("account_kind")
    val accountValue = text("account_value")
    val name = text("name")
    val lastUsedAt = long("last_used_at")

    // Tells `upsert` what a repeated payment replaces.
    override val primaryKey = PrimaryKey(userId, accountKind, accountValue)
}

private object Codes : Table("transfers_payment_code") {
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
