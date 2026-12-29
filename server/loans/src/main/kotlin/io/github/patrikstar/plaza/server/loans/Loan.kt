package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.ScheduledPayment
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** What the bank lends in [currency]. */
internal class LoanTerms(
    val currency: Currency,
    val rateBasisPoints: Int,
    val minMinor: Long,
    val maxMinor: Long,
    val offerStepMinor: Long,
)

/**
 * @property monthsCharged how many months have their interest on the ledger.
 * @property paidOn the day of every payment made, by its number.
 */
internal data class Loan(
    val id: UUID,
    val userId: UUID,
    val accountId: UUID,
    val currency: Currency,
    val amountMinor: Long,
    val months: Int,
    val rateBasisPoints: Int,
    val startedOn: LocalDate,
    val monthsCharged: Int = 0,
    val paidOn: Map<Int, LocalDate> = emptyMap(),
    val repaidOn: LocalDate? = null,
) {
    val payments: List<ScheduledPayment> by lazy {
        LoanSchedule.payments(amountMinor, rateBasisPoints, months, startedOn)
    }

    val isOpen: Boolean get() = repaidOn == null

    /** What every month takes; the last one may be a little less. */
    val paymentMinor: Long get() = payments.first().amountMinor

    /** The oldest first. */
    fun unpaidUntil(today: LocalDate): List<ScheduledPayment> =
        if (isOpen) payments.filter { it.dueOn <= today && it.number !in paidOn } else emptyList()

    /** The due day itself isn't too late. */
    fun isOverdue(today: LocalDate): Boolean = unpaidUntil(today).any { it.dueOn < today }

    /** With the interest of the months that are over; the ledger has the same number once they are charged. */
    fun owedMinor(today: LocalDate): Long {
        if (!isOpen) return 0
        val interest = payments.filter { it.dueOn <= today }.sumOf { it.interestMinor }
        return amountMinor + interest - payments.filter { it.number in paidOn }.sumOf { it.amountMinor }
    }

    /** What this month has cost until [today], by its days. */
    fun interestSinceLastDayMinor(today: LocalDate): Long {
        val next = payments.firstOrNull { it.dueOn > today }
        if (!isOpen || next == null) return 0
        val begin = payments.lastOrNull { it.dueOn <= today }?.dueOn ?: startedOn
        val days = begin.daysUntil(next.dueOn)
        return (next.interestMinor * begin.daysUntil(today) + days / 2) / days
    }

    fun payoffMinor(today: LocalDate): Long = owedMinor(today) + interestSinceLastDayMinor(today)
}

/**
 * @property income known only while it is [LoanApplicationStatuses.PENDING].
 * @property offerMinor the smaller amount the bank would lend, until [offerEndsAt].
 */
internal data class LoanApplication(
    val id: UUID,
    val userId: UUID,
    val currency: Currency,
    val amountMinor: Long,
    val months: Int,
    val rateBasisPoints: Int,
    val sentAt: Long,
    val income: Income?,
    val status: String = LoanApplicationStatuses.PENDING,
    val rejection: String? = null,
    val offerMinor: Long? = null,
    val offerEndsAt: Long? = null,
) {
    /** An offer that nobody answered is over by itself. */
    fun statusAt(now: Long): String =
        if (status == LoanApplicationStatuses.OFFERED && checkNotNull(offerEndsAt) <= now) {
            LoanApplicationStatuses.EXPIRED
        } else {
            status
        }

    /** For the bank's answer, or for the customer's. */
    fun isWaitingAt(now: Long): Boolean =
        statusAt(now) in setOf(LoanApplicationStatuses.PENDING, LoanApplicationStatuses.OFFERED)
}

/**
 * A plain class: it must not get into a log through `toString()`.
 *
 * @property decideAt when the answer is due.
 */
internal class Income(val monthlyMinor: Long, val employment: String, val decideAt: Long)
