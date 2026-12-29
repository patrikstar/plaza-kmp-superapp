package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionStatuses
import io.github.patrikstar.plaza.server.common.inTransaction
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import java.time.Clock
import java.util.UUID
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.core.sum
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** A person's accounts, locked until the transaction ends. Every changed ledger line takes a [nextVersion]. */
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
    val savings: SavingsTerms? = null,
) {
    val isOpen: Boolean get() = closedAt == null

    val isCurrent: Boolean get() = kind == AccountKinds.CURRENT
}

/** @property interestDueAt when the interest of the first unpaid month is paid: the beginning of the month after it. */
internal class SavingsTerms(val rateBasisPoints: Int, val interestDueAt: Long)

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
    val closedAt: Long? = null,
) {
    val isOpen: Boolean get() = closedAt == null
}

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
    val status: String? = null,
    val purpose: String? = null,
    val cardId: UUID? = null,
    val categoryKey: String? = null,
)

/** A line of the bank itself, or between two accounts of one person. */
internal fun Customer.newLine(
    accountId: UUID,
    amountMinor: Long,
    kind: String,
    title: String,
    clock: Clock,
) = LedgerLine(
    id = UUID.randomUUID(),
    userId = userId,
    accountId = accountId,
    amountMinor = amountMinor,
    kind = kind,
    title = title,
    paymentId = null,
    occurredAt = clock.millis(),
    version = nextVersion(),
)

internal class Movement(val occurredAt: Long, val amountMinor: Long)

internal class AccountsStore(private val database: Database) {
    /** See [inTransaction]. */
    suspend fun <R> transaction(block: AccountsRecords.() -> R): R =
        database.inTransaction { AccountsRecords.block() }
}

/** Works inside a [AccountsStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object AccountsRecords {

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

    /** Without the accounts of loans, like every function here that doesn't name them. */
    fun accounts(userId: UUID): List<AccountRecord> = Accounts.selectAll()
        .where { (Accounts.userId eq userId) and isNoLoan }
        .orderBy(Accounts.openedAt to SortOrder.ASC, Accounts.id to SortOrder.ASC)
        .map { it.toAccount() }

    fun findAccount(id: UUID): AccountRecord? =
        Accounts.selectAll().where { (Accounts.id eq id) and isNoLoan }.singleOrNull()?.toAccount()

    fun findLoanAccount(id: UUID): AccountRecord? = Accounts.selectAll()
        .where { (Accounts.id eq id) and (Accounts.kind eq AccountKinds.LOAN) }
        .singleOrNull()?.toAccount()

    /** One that no account has, not even a closed one or a loan's. */
    fun newIban(numbers: PlazaNumbers): String =
        generateSequence { numbers.iban() }.first { findAccountByIban(it) == null }

    /** Of any kind, also a loan's. */
    fun findAccountByIban(iban: String): AccountRecord? =
        Accounts.selectAll().where { Accounts.iban eq iban }.singleOrNull()?.toAccount()

    /** Also a closed one. */
    fun findCardByNumber(number: String): CardRecord? =
        Cards.selectAll().where { Cards.number eq number }.singleOrNull()?.toCard()

    /** `false` if there is an account with this id already, anybody's. */
    fun addAccount(account: AccountRecord): Boolean = Accounts.insertIgnore {
        it[id] = account.id
        it[userId] = account.userId
        it[kind] = account.kind
        it[name] = account.name
        it[iban] = account.iban
        it[currencyCode] = account.currency.code
        it[openedAt] = account.openedAt
        it[rateBasisPoints] = account.savings?.rateBasisPoints
        it[interestDueAt] = account.savings?.interestDueAt
    }.insertedCount > 0

    /** What new savings earn, by currency code. */
    fun savingsRates(): Map<String, Int> =
        SavingsRates.selectAll().associate { it[SavingsRates.currencyCode] to it[SavingsRates.rateBasisPoints] }

    /** Open savings that have a month to be paid for at [now]. */
    fun dueForInterest(now: Long, limit: Int): List<AccountRecord> = Accounts.selectAll()
        .where { (Accounts.interestDueAt lessEq now) and Accounts.closedAt.isNull() }
        .orderBy(Accounts.interestDueAt to SortOrder.ASC, Accounts.id to SortOrder.ASC)
        .limit(limit)
        .map { it.toAccount() }

    fun setInterestDueAt(id: UUID, interestDueAt: Long) {
        Accounts.update({ Accounts.id eq id }) { it[Accounts.interestDueAt] = interestDueAt }
    }

    /** When and how much, for every line of the account before [until]. */
    fun movements(accountId: UUID, until: Long): List<Movement> = Lines.select(Lines.occurredAt, Lines.amountMinor)
        .where { (Lines.accountId eq accountId) and (Lines.occurredAt less until) }
        .map { Movement(it[Lines.occurredAt], it[Lines.amountMinor]) }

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

    /** The oldest first, closed ones too. */
    fun cards(accountIds: Collection<UUID>): List<CardRecord> =
        Cards.selectAll()
            .where { Cards.accountId inList accountIds }
            .orderBy(Cards.issuedAt to SortOrder.ASC, Cards.id to SortOrder.ASC)
            .map { it.toCard() }

    /** Also a closed one. */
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

    fun closeCard(id: UUID, closedAt: Long) {
        Cards.update({ Cards.id eq id }) { it[Cards.closedAt] = closedAt }
    }

    fun hasPendingPayment(accountId: UUID): Boolean = Lines.selectAll()
        .where { (Lines.accountId eq accountId) and (Lines.status eq TransactionStatuses.PENDING) }
        .limit(1)
        .any()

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
            it[status] = line.status
            it[purpose] = line.purpose
            it[cardId] = line.cardId
            it[categoryKey] = line.categoryKey
        }
    }

    /** The line of the payment is [status] from [version] on. */
    fun settleLine(userId: UUID, paymentId: UUID, status: String, version: Long) {
        Lines.update({ (Lines.userId eq userId) and (Lines.paymentId eq paymentId) }) {
            it[Lines.status] = status
            it[Lines.version] = version
        }
    }

    /** Changed after [version], in the order they changed; not what happened on the account of a loan. */
    fun linesAfter(userId: UUID, version: Long, limit: Int): List<LedgerLine> = Lines.selectAll()
        .where { (Lines.userId eq userId) and (Lines.version greater version) and isNotOfALoan(userId) }
        .orderBy(Lines.version, SortOrder.ASC)
        .limit(limit)
        .map { it.toLine() }

    private val isNoLoan get() = Accounts.kind neq AccountKinds.LOAN

    private fun isNotOfALoan(userId: UUID) = Lines.accountId notInSubQuery Accounts.select(Accounts.id)
        .where { (Accounts.userId eq userId) and (Accounts.kind eq AccountKinds.LOAN) }

    private fun ResultRow.toAccount() = AccountRecord(
        id = this[Accounts.id],
        userId = this[Accounts.userId],
        kind = this[Accounts.kind],
        name = this[Accounts.name],
        iban = this[Accounts.iban],
        currency = bankCurrency(this[Accounts.currencyCode]),
        openedAt = this[Accounts.openedAt],
        closedAt = this[Accounts.closedAt],
        savings = this[Accounts.rateBasisPoints]?.let { rate ->
            SavingsTerms(rate, checkNotNull(this[Accounts.interestDueAt]))
        },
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
        closedAt = this[Cards.closedAt],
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
        status = this[Lines.status],
        purpose = this[Lines.purpose],
        cardId = this[Lines.cardId],
        categoryKey = this[Lines.categoryKey],
    )
}

private object Customers : Table("accounts_customer") {
    val userId = javaUUID("user_id")
    val version = long("version")
}

private object Accounts : Table("accounts_account") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val kind = text("kind")
    val name = text("name")
    val iban = text("iban")
    val currencyCode = text("currency_code")
    val openedAt = long("opened_at")
    val closedAt = long("closed_at").nullable()
    val rateBasisPoints = integer("rate_basis_points").nullable()
    val interestDueAt = long("interest_due_at").nullable()
}

private object SavingsRates : Table("accounts_savings_rate") {
    val currencyCode = text("currency_code")
    val rateBasisPoints = integer("rate_basis_points")
}

private object Cards : Table("accounts_card") {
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
    val closedAt = long("closed_at").nullable()
}

private object Lines : Table("accounts_transaction") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val amountMinor = long("amount_minor")
    val kind = text("kind")
    val title = text("title")
    val paymentId = javaUUID("payment_id").nullable()
    val occurredAt = long("occurred_at")
    val version = long("version")
    val status = text("status").nullable()
    val purpose = text("purpose").nullable()
    val cardId = javaUUID("card_id").nullable()
    val categoryKey = text("category_key").nullable()
}
