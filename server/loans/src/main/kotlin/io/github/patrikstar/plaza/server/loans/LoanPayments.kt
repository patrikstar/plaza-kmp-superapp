package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoansApiErrorCodes
import io.github.patrikstar.plaza.feature.loans.contract.RepayLoanRequest
import io.github.patrikstar.plaza.server.common.BANK_NAME
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.bankDay
import io.github.patrikstar.plaza.server.common.beginsAt
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.repeatEvery
import io.github.patrikstar.plaza.server.common.tryNow
import io.github.patrikstar.plaza.server.common.uuid
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import org.slf4j.LoggerFactory

/**
 * Takes the payments of loans from the current accounts (ADR-055). The money and the note that a month is paid are written in one
 * transaction, so neither a crash nor a second server can take it twice.
 */
internal class LoanPayments(
    private val store: LoansStore,
    private val changes: LoanChanges,
    private val clock: Clock,
) {
    suspend fun takeDue() = store.transaction { dueForCheck(clock.millis(), AT_ONCE) }.forEach { due ->
        // One that can't be paid doesn't hold back the others.
        tryNow(logger, "The loan ${due.id} waits for its payment") {
            changes.change(due.userId) { records.findLoan(due.id)?.let { payDue(it) } }
        }
    }

    /** The user doesn't want to wait for the next try. */
    suspend fun payDueNow(userId: UUID, loanId: String) {
        val id = uuid(loanId)
        // Refused only after the transaction: the payments that could be made stay made.
        val left = changes.change(userId) { payDue(requireOwn(id)).unpaidUntil(today()) }
        if (left.isNotEmpty()) throw notEnoughMoney()
    }

    suspend fun repay(userId: UUID, loanId: String, request: RepayLoanRequest) {
        val id = uuid(loanId)
        changes.change(userId) {
            val loan = requireOwn(id)
            if (!loan.isOpen) return@change
            val today = today()
            // The user agreed to the amount they saw.
            if (loan.payoffMinor(today) != request.amountMinor) throw amountChanged()
            val from = payer(loan)
            if (money.balance(from) < request.amountMinor) throw notEnoughMoney()
            val charged = chargeInterest(loan, today)
            addInterest(charged, loan.interestSinceLastDayMinor(today))
            move(charged, from, request.amountMinor)
            close(charged, today)
        }
    }

    /** The oldest first, each in full, as far as the money goes. */
    private fun LoanChange.payDue(loan: Loan): Loan {
        if (!loan.isOpen) return loan
        val today = today()
        val charged = chargeInterest(loan, today)
        val from = payer(loan)
        val made = charged.unpaidUntil(today).takeWhile { payment ->
            val isEnough = money.balance(from) >= payment.amountMinor
            if (isEnough) {
                move(charged, from, payment.amountMinor)
                records.addPayment(loan.id, payment.number, today)
            }
            isEnough
        }
        val paid = charged.copy(paidOn = charged.paidOn + made.associate { it.number to today })
        if (paid.paidOn.size == paid.months) return close(paid, today)
        records.updateLoan(paid, checkAt = nextCheckAt(paid, today))
        return paid
    }

    /** The interest of every month that is over goes on the ledger once, whether it is paid or not. */
    private fun LoanChange.chargeInterest(loan: Loan, today: LocalDate): Loan {
        val over = loan.payments.filter { it.dueOn <= today }
        over.drop(loan.monthsCharged).forEach { addInterest(loan, it.interestMinor) }
        return loan.copy(monthsCharged = over.size)
    }

    private fun LoanChange.addInterest(loan: Loan, amountMinor: Long) {
        if (amountMinor > 0) money.add(accountOf(loan), LedgerEntry(-amountMinor, EntryKind.Interest, BANK_NAME))
    }

    private fun LoanChange.move(loan: Loan, from: LedgerAccount, amountMinor: Long) {
        money.add(from, LedgerEntry(-amountMinor, EntryKind.LoanPayment, BANK_NAME))
        money.add(accountOf(loan), LedgerEntry(amountMinor, EntryKind.LoanPayment, from.name))
    }

    private fun LoanChange.close(loan: Loan, today: LocalDate): Loan {
        money.closeLoan(accountOf(loan))
        return loan.copy(repaidOn = today).also { records.updateLoan(it, checkAt = null) }
    }

    /** An open loan keeps it open: see [LoansNotPaidBack]. */
    private fun LoanChange.payer(loan: Loan): LedgerAccount =
        checkNotNull(currentAccount(loan.currency)) { "Nothing to pay the loan ${loan.id} from" }

    /** In an hour while something isn't paid, but also when the day ends: then it is overdue, and the apps hear of it. */
    private fun nextCheckAt(loan: Loan, today: LocalDate): Long = if (loan.unpaidUntil(today).isEmpty()) {
        loan.payments.first { it.dueOn > today }.dueOn.toJavaLocalDate().beginsAt()
    } else {
        minOf(
            clock.millis() + RETRY_PERIOD.inWholeMilliseconds,
            today.toJavaLocalDate().plusDays(1).beginsAt(),
        )
    }

    private fun LoanChange.requireOwn(id: UUID): Loan =
        records.findLoan(id)?.takeIf { it.userId == userId } ?: throw notFound("This loan")

    private fun today(): LocalDate = clock.instant().bankDay().toKotlinLocalDate()

    private companion object {
        const val AT_ONCE = 100
        val RETRY_PERIOD = 1.hours
    }
}

/** What is due is in the database, so a restart loses nothing, and several servers can do this at once. */
internal suspend fun takeLoanPayments(payments: LoanPayments): Nothing =
    repeatEvery(PERIOD, logger, "Loans wait for the next try") { payments.takeDue() }

private fun notEnoughMoney() = conflict(LoansApiErrorCodes.NOT_ENOUGH_MONEY, "There isn't enough money on the account")

private fun amountChanged() = conflict(LoansApiErrorCodes.AMOUNT_CHANGED, "Another amount is owed now")

private val PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.loans.LoanPayments")
