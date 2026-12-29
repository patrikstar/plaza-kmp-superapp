package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.server.common.inTransaction
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import java.util.UUID
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Whose [id] it is, for locking the money first. */
internal class Owned(val id: UUID, val userId: UUID)

internal class LoansStore(private val database: Database) {
    /** See [inTransaction]. */
    suspend fun <R> transaction(block: LoansRecords.() -> R): R = database.inTransaction { LoansRecords.block() }
}

/**
 * Works inside a [LoansStore.transaction] only. The tables are created by `db/migration`, not from these objects. Nothing here is
 * locked: whoever writes has locked the money of the owner before (see [LoanChanges]).
 */
internal object LoansRecords {

    fun terms(): List<LoanTerms> = Terms.selectAll().map {
        LoanTerms(
            currency = bankCurrency(it[Terms.currencyCode]),
            rateBasisPoints = it[Terms.rateBasisPoints],
            minMinor = it[Terms.minMinor],
            maxMinor = it[Terms.maxMinor],
            offerStepMinor = it[Terms.offerStepMinor],
        )
    }

    /** The oldest first. */
    fun applicationsOf(userId: UUID): List<LoanApplication> = Applications.selectAll()
        .where { Applications.userId eq userId }
        .orderBy(Applications.sentAt)
        .map { it.toApplication() }

    fun findApplication(id: UUID): LoanApplication? =
        Applications.selectAll().where { Applications.id eq id }.singleOrNull()?.toApplication()

    /** `false` if there is one with this id, anybody's. */
    fun addApplication(application: LoanApplication): Boolean = Applications.insertIgnore {
        it[id] = application.id
        it[userId] = application.userId
        it[currencyCode] = application.currency.code
        it[amountMinor] = application.amountMinor
        it[months] = application.months
        it[rateBasisPoints] = application.rateBasisPoints
        it[sentAt] = application.sentAt
        it.write(application)
    }.insertedCount > 0

    fun updateApplication(application: LoanApplication) {
        Applications.update({ Applications.id eq application.id }) { it.write(application) }
    }

    fun dueForAnswer(now: Long, limit: Int): List<Owned> = Applications.select(Applications.id, Applications.userId)
        .where { Applications.decideAt lessEq now }
        .orderBy(Applications.decideAt)
        .limit(limit)
        .map { Owned(it[Applications.id], it[Applications.userId]) }

    fun answerLater(id: UUID, at: Long) {
        Applications.update({ (Applications.id eq id) and (Applications.status eq LoanApplicationStatuses.PENDING) }) {
            it[decideAt] = at
        }
    }

    /** The oldest first, repaid ones too. */
    fun loansOf(userId: UUID): List<Loan> {
        val rows = Loans.innerJoin(Applications).select(Loans.columns)
            .where { Loans.userId eq userId }
            .orderBy(Applications.sentAt)
            .toList()
        val payments = paymentsOf(rows.map { it[Loans.id] })
        return rows.map { it.toLoan(payments[it[Loans.id]].orEmpty()) }
    }

    fun findLoan(id: UUID): Loan? = Loans.selectAll().where { Loans.id eq id }.singleOrNull()
        ?.toLoan(paymentsOf(listOf(id))[id].orEmpty())

    fun openCurrenciesOf(userId: UUID): Set<Currency> = Loans.select(Loans.currencyCode)
        .where { (Loans.userId eq userId) and Loans.repaidOn.isNull() }
        .mapTo(mutableSetOf()) { bankCurrency(it[Loans.currencyCode]) }

    fun addLoan(loan: Loan, checkAt: Long) {
        Loans.insert {
            it[id] = loan.id
            it[userId] = loan.userId
            it[accountId] = loan.accountId
            it[currencyCode] = loan.currency.code
            it[amountMinor] = loan.amountMinor
            it[months] = loan.months
            it[rateBasisPoints] = loan.rateBasisPoints
            it[startedOn] = loan.startedOn.toString()
            it[Loans.checkAt] = checkAt
        }
    }

    /** @param checkAt `null` once it is repaid. */
    fun updateLoan(loan: Loan, checkAt: Long?) {
        Loans.update({ Loans.id eq loan.id }) {
            it[monthsCharged] = loan.monthsCharged
            it[repaidOn] = loan.repaidOn?.toString()
            it[Loans.checkAt] = checkAt
        }
    }

    fun addPayment(loanId: UUID, number: Int, paidOn: LocalDate) {
        Payments.insert {
            it[Payments.loanId] = loanId
            it[Payments.number] = number
            it[Payments.paidOn] = paidOn.toString()
        }
    }

    fun dueForCheck(now: Long, limit: Int): List<Owned> = Loans.select(Loans.id, Loans.userId)
        .where { Loans.checkAt lessEq now }
        .orderBy(Loans.checkAt)
        .limit(limit)
        .map { Owned(it[Loans.id], it[Loans.userId]) }

    /** By loan, then by number. */
    private fun paymentsOf(loanIds: Collection<UUID>): Map<UUID, Map<Int, LocalDate>> = Payments.selectAll()
        .where { Payments.loanId inList loanIds }
        .groupBy { it[Payments.loanId] }
        .mapValues { (_, rows) -> rows.associate { it[Payments.number] to LocalDate.parse(it[Payments.paidOn]) } }

    private fun UpdateBuilder<*>.write(application: LoanApplication) {
        this[Applications.status] = application.status
        this[Applications.incomeMinor] = application.income?.monthlyMinor
        this[Applications.employment] = application.income?.employment
        this[Applications.decideAt] = application.income?.decideAt
        this[Applications.rejection] = application.rejection
        this[Applications.offerMinor] = application.offerMinor
        this[Applications.offerEndsAt] = application.offerEndsAt
    }

    private fun ResultRow.toApplication() = LoanApplication(
        id = this[Applications.id],
        userId = this[Applications.userId],
        currency = bankCurrency(this[Applications.currencyCode]),
        amountMinor = this[Applications.amountMinor],
        months = this[Applications.months],
        rateBasisPoints = this[Applications.rateBasisPoints],
        sentAt = this[Applications.sentAt],
        income = this[Applications.incomeMinor]?.let { monthly ->
            Income(
                monthlyMinor = monthly,
                employment = checkNotNull(this[Applications.employment]),
                decideAt = checkNotNull(this[Applications.decideAt]),
            )
        },
        status = this[Applications.status],
        rejection = this[Applications.rejection],
        offerMinor = this[Applications.offerMinor],
        offerEndsAt = this[Applications.offerEndsAt],
    )

    private fun ResultRow.toLoan(paidOn: Map<Int, LocalDate>) = Loan(
        id = this[Loans.id],
        userId = this[Loans.userId],
        accountId = this[Loans.accountId],
        currency = bankCurrency(this[Loans.currencyCode]),
        amountMinor = this[Loans.amountMinor],
        months = this[Loans.months],
        rateBasisPoints = this[Loans.rateBasisPoints],
        startedOn = LocalDate.parse(this[Loans.startedOn]),
        monthsCharged = this[Loans.monthsCharged],
        paidOn = paidOn,
        repaidOn = this[Loans.repaidOn]?.let(LocalDate::parse),
    )
}

private object Terms : Table("loans_terms") {
    val currencyCode = text("currency_code")
    val rateBasisPoints = integer("rate_basis_points")
    val minMinor = long("min_minor")
    val maxMinor = long("max_minor")
    val offerStepMinor = long("offer_step_minor")
}

private object Applications : Table("loans_application") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val currencyCode = text("currency_code")
    val amountMinor = long("amount_minor")
    val months = integer("months")
    val rateBasisPoints = integer("rate_basis_points")
    val status = text("status")
    val sentAt = long("sent_at")
    val incomeMinor = long("income_minor").nullable()
    val employment = text("employment").nullable()
    val decideAt = long("decide_at").nullable()
    val rejection = text("rejection").nullable()
    val offerMinor = long("offer_minor").nullable()
    val offerEndsAt = long("offer_ends_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

private object Loans : Table("loans_loan") {
    val id = javaUUID("id").references(Applications.id)
    val userId = javaUUID("user_id")
    val accountId = javaUUID("account_id")
    val currencyCode = text("currency_code")
    val amountMinor = long("amount_minor")
    val months = integer("months")
    val rateBasisPoints = integer("rate_basis_points")
    val startedOn = text("started_on")
    val monthsCharged = integer("months_charged")
    val checkAt = long("check_at").nullable()
    val repaidOn = text("repaid_on").nullable()
}

private object Payments : Table("loans_payment") {
    val loanId = javaUUID("loan_id")
    val number = integer("number")
    val paidOn = text("paid_on")
}
