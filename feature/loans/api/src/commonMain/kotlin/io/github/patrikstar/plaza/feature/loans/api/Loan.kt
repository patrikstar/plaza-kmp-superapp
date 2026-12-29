package io.github.patrikstar.plaza.feature.loans.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate

/** A loan has the id of its application. */
@JvmInline
public value class LoanId(public val value: String)

/**
 * Money the bank has lent me (ADR-055). Every day is the bank's, in Kyiv, wherever the phone is.
 *
 * @property amount what was lent.
 * @property rateBasisPoints a year, in hundredths of a percent.
 * @property owed what is left of it, with the interest of the months that are over.
 * @property payoff what paying everything back at once takes; it grows a little every day.
 * @property payments the whole schedule; once the loan is repaid, only the payments that were made.
 */
public data class Loan(
    val id: LoanId,
    val amount: Money,
    val months: Int,
    val rateBasisPoints: Int,
    val startedOn: LocalDate,
    val status: LoanStatus,
    val owed: Money,
    val payoff: Money,
    val payments: List<LoanPayment>,
    val repaidOn: LocalDate? = null,
) {
    /** The oldest one that isn't made. */
    val nextPayment: LoanPayment? get() = payments.firstOrNull { it.status != LoanPaymentStatus.Paid }

    /** What should have been paid by now, today included; `null` when there is nothing. */
    val due: Money?
        get() = payments
            .filter { it.status == LoanPaymentStatus.Due || it.status == LoanPaymentStatus.Overdue }
            .takeIf { it.isNotEmpty() }
            ?.fold(Money.zero(amount.currency)) { sum, payment -> sum + payment.amount }
}

public enum class LoanStatus {
    Active,

    /** The day of a payment is over, and it isn't made. */
    Overdue,
    Repaid,
}

/** @property number from 1. */
public data class LoanPayment(
    val number: Int,
    val dueOn: LocalDate,
    val amount: Money,
    val status: LoanPaymentStatus,
    val paidOn: LocalDate? = null,
)

public enum class LoanPaymentStatus {
    Planned,

    /** Today is the day, and the money isn't there yet. */
    Due,
    Overdue,
    Paid,
}
