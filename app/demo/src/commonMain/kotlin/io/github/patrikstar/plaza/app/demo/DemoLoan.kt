package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermResponse
import io.github.patrikstar.plaza.feature.loans.contract.ScheduledPayment
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus

/** A loan whose payments were all made on their days: the demo is too short for the next one. */
internal data class DemoLoan(
    val id: String,
    val currency: String,
    val amountMinor: Long,
    val months: Int,
    val rateBasisPoints: Int,
    val startedOn: LocalDate,
    val repaidOn: LocalDate? = null,
) {
    private val payments = LoanSchedule.payments(amountMinor, rateBasisPoints, months, startedOn)

    fun paid(today: LocalDate): List<ScheduledPayment> = payments.filter { it.dueOn <= today }

    fun toResponse(today: LocalDate): LoanResponse {
        val paid = paid(today)
        val isRepaid = repaidOn != null
        return LoanResponse(
            id = id,
            currency = currency,
            amountMinor = amountMinor,
            months = months,
            rateBasisPoints = rateBasisPoints,
            startedOn = startedOn.toString(),
            status = if (isRepaid) LoanStatuses.REPAID else LoanStatuses.ACTIVE,
            owedMinor = if (isRepaid) 0 else owedMinor(paid),
            payoffMinor = if (isRepaid) 0 else payoffMinor(today),
            payments = payments.filter { !isRepaid || it in paid }.map {
                val isPaid = it in paid
                LoanPaymentResponse(
                    number = it.number,
                    dueOn = it.dueOn.toString(),
                    amountMinor = it.amountMinor,
                    status = if (isPaid) LoanPaymentStatuses.PAID else LoanPaymentStatuses.PLANNED,
                    paidOn = if (isPaid) it.dueOn.toString() else null,
                )
            },
            repaidOn = repaidOn?.toString(),
        )
    }

    private fun owedMinor(paid: List<ScheduledPayment>) = amountMinor - paid.sumOf { it.amountMinor - it.interestMinor }

    /** With this month's interest up to [today], by the server's rule. */
    fun payoffMinor(today: LocalDate): Long {
        val paid = paid(today)
        val next = payments.first { it.dueOn > today }
        val begin = paid.lastOrNull()?.dueOn ?: startedOn
        val days = begin.daysUntil(next.dueOn)
        return owedMinor(paid) + (next.interestMinor * begin.daysUntil(today) + days / 2) / days
    }
}

/** The one that is there when a demo starts: three payments are made, and the next one is weeks away. */
internal fun demoLoan(today: LocalDate) = DemoLoan(
    id = "demo-loan",
    currency = "UAH",
    amountMinor = 60_000_00,
    months = 12,
    rateBasisPoints = demoLoanTerms.first { it.currency == "UAH" }.rateBasisPoints,
    startedOn = today.minus(3, DateTimeUnit.MONTH).minus(8, DateTimeUnit.DAY),
)

/** The same as on the server. */
internal val demoLoanTerms = listOf(
    LoanTermResponse("UAH", 2_400, 5_000_00, 500_000_00),
    LoanTermResponse("EUR", 900, 200_00, 20_000_00),
    LoanTermResponse("USD", 1_100, 200_00, 20_000_00),
)
