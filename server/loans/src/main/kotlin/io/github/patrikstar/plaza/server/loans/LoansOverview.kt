package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansRules
import io.github.patrikstar.plaza.feature.loans.contract.ScheduledPayment
import io.github.patrikstar.plaza.server.common.bankDay
import java.time.Clock
import java.util.UUID
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toKotlinLocalDate

/** What the apps show. States that only depend on the day are never stored. */
internal class LoansOverview(private val store: LoansStore, private val clock: Clock) {

    suspend fun mine(userId: UUID): LoansResponse {
        val now = clock.instant()
        val today = now.bankDay().toKotlinLocalDate()
        return store.transaction {
            LoansResponse(
                loans = loansOf(userId).map { it.toResponse(today) },
                applications = applicationsOf(userId).associateBy { it.currency }.values
                    .map { it.toResponse(now.toEpochMilli()) },
            )
        }
    }

    suspend fun terms(): LoanTermsResponse = LoanTermsResponse(
        store.transaction { terms() }.sortedBy { LoansRules.CURRENCIES.indexOf(it.currency.code) }
            .map { LoanTermResponse(it.currency.code, it.rateBasisPoints, it.minMinor, it.maxMinor) },
    )
}

private fun Loan.toResponse(today: LocalDate) = LoanResponse(
    id = id.toString(),
    currency = currency.code,
    amountMinor = amountMinor,
    months = months,
    rateBasisPoints = rateBasisPoints,
    startedOn = startedOn.toString(),
    status = when {
        !isOpen -> LoanStatuses.REPAID
        isOverdue(today) -> LoanStatuses.OVERDUE
        else -> LoanStatuses.ACTIVE
    },
    owedMinor = owedMinor(today),
    payoffMinor = payoffMinor(today),
    payments = payments.filter { isOpen || it.number in paidOn }.map { it.toResponse(paidOn[it.number], today) },
    repaidOn = repaidOn?.toString(),
)

private fun ScheduledPayment.toResponse(paidOn: LocalDate?, today: LocalDate) = LoanPaymentResponse(
    number = number,
    dueOn = dueOn.toString(),
    amountMinor = amountMinor,
    status = when {
        paidOn != null -> LoanPaymentStatuses.PAID
        dueOn < today -> LoanPaymentStatuses.OVERDUE
        dueOn == today -> LoanPaymentStatuses.DUE
        else -> LoanPaymentStatuses.PLANNED
    },
    paidOn = paidOn?.toString(),
)

private fun LoanApplication.toResponse(now: Long): LoanApplicationResponse {
    val status = statusAt(now)
    val isOffered = status == LoanApplicationStatuses.OFFERED
    return LoanApplicationResponse(
        id = id.toString(),
        currency = currency.code,
        amountMinor = amountMinor,
        months = months,
        rateBasisPoints = rateBasisPoints,
        status = status,
        sentAt = sentAt,
        rejection = rejection,
        offerMinor = offerMinor.takeIf { isOffered },
        offerEndsAt = offerEndsAt.takeIf { isOffered },
    )
}
