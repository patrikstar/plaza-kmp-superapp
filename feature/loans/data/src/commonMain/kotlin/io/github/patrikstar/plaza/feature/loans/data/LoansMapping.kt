package io.github.patrikstar.plaza.feature.loans.data

import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanApplication
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoanPayment
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanRejection
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermResponse
import io.github.patrikstar.plaza.feature.loans.database.LoanApplicationEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanPaymentEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanTermsEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanWithPayments
import io.github.patrikstar.plaza.feature.loans.domain.LoanDraft
import io.github.patrikstar.plaza.feature.loans.domain.LoanEmployment
import io.github.patrikstar.plaza.feature.loans.domain.LoanTerms
import io.github.patrikstar.plaza.shared.kernel.Money
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

internal fun LoanResponse.toEntity() = LoanEntity(
    id = id,
    currencyCode = currency,
    amountMinor = amountMinor,
    months = months,
    rateBasisPoints = rateBasisPoints,
    startedOn = startedOn,
    status = status,
    owedMinor = owedMinor,
    payoffMinor = payoffMinor,
    repaidOn = repaidOn,
)

internal fun LoanResponse.paymentEntities(): List<LoanPaymentEntity> =
    payments.map { LoanPaymentEntity(id, it.number, it.dueOn, it.amountMinor, it.status, it.paidOn) }

internal fun LoanApplicationResponse.toEntity() = LoanApplicationEntity(
    id = id,
    currencyCode = currency,
    amountMinor = amountMinor,
    months = months,
    rateBasisPoints = rateBasisPoints,
    status = status,
    sentAt = sentAt,
    rejection = rejection,
    offerMinor = offerMinor,
    offerEndsAt = offerEndsAt,
)

internal fun LoanTermResponse.toEntity(position: Int) = LoanTermsEntity(
    currencyCode = currency,
    position = position,
    rateBasisPoints = rateBasisPoints,
    minMinor = minAmountMinor,
    maxMinor = maxAmountMinor,
)

internal fun LoanWithPayments.toDomain(): Loan {
    val currency = bankCurrency(loan.currencyCode)
    return Loan(
        id = LoanId(loan.id),
        amount = Money(loan.amountMinor, currency),
        months = loan.months,
        rateBasisPoints = loan.rateBasisPoints,
        startedOn = LocalDate.parse(loan.startedOn),
        status = when (loan.status) {
            LoanStatuses.OVERDUE -> LoanStatus.Overdue
            LoanStatuses.REPAID -> LoanStatus.Repaid
            // A newer server may tell more of them apart.
            else -> LoanStatus.Active
        },
        owed = Money(loan.owedMinor, currency),
        payoff = Money(loan.payoffMinor, currency),
        payments = payments.sortedBy { it.number }.map { payment ->
            LoanPayment(
                number = payment.number,
                dueOn = LocalDate.parse(payment.dueOn),
                amount = Money(payment.amountMinor, currency),
                status = when (payment.status) {
                    LoanPaymentStatuses.DUE -> LoanPaymentStatus.Due
                    LoanPaymentStatuses.OVERDUE -> LoanPaymentStatus.Overdue
                    LoanPaymentStatuses.PAID -> LoanPaymentStatus.Paid
                    else -> LoanPaymentStatus.Planned
                },
                paidOn = payment.paidOn?.let(LocalDate::parse),
            )
        },
        repaidOn = loan.repaidOn?.let(LocalDate::parse),
    )
}

/** `null` for a status of a newer server: there is nothing true to say about it. */
internal fun LoanApplicationEntity.toDomain(): LoanApplication? {
    val currency = bankCurrency(currencyCode)
    return LoanApplication(
        id = LoanId(id),
        amount = Money(amountMinor, currency),
        months = months,
        rateBasisPoints = rateBasisPoints,
        sentOn = sentAt.bankDay(),
        state = when (status) {
            LoanApplicationStatuses.PENDING -> LoanApplicationState.Pending
            LoanApplicationStatuses.APPROVED -> LoanApplicationState.Approved
            LoanApplicationStatuses.OFFERED -> LoanApplicationState.Offered(
                amount = Money(offerMinor ?: return null, currency),
                endsOn = (offerEndsAt ?: return null).bankDay(),
            )
            LoanApplicationStatuses.REJECTED -> LoanApplicationState.Rejected(rejection?.let(::rejectionOf))
            LoanApplicationStatuses.DECLINED -> LoanApplicationState.Declined
            LoanApplicationStatuses.EXPIRED -> LoanApplicationState.Expired
            else -> return null
        },
    )
}

internal fun LoanTermsEntity.toDomain(): LoanTerms {
    val currency = bankCurrency(currencyCode)
    return LoanTerms(rateBasisPoints, Money(minMinor, currency), Money(maxMinor, currency))
}

internal fun LoanDraft.toApi() = LoanApplicationRequest(
    currency = amount.currency.code,
    amountMinor = amount.amountMinor,
    months = months,
    incomeMinor = income.amountMinor,
    employment = when (employment) {
        LoanEmployment.Employed -> LoanEmployments.EMPLOYED
        LoanEmployment.SelfEmployed -> LoanEmployments.SELF_EMPLOYED
        LoanEmployment.Retired -> LoanEmployments.RETIRED
        LoanEmployment.Student -> LoanEmployments.STUDENT
        LoanEmployment.NotWorking -> LoanEmployments.NOT_WORKING
    },
)

private fun rejectionOf(key: String): LoanRejection? = when (key) {
    LoanRejections.OVERDUE_LOAN -> LoanRejection.OverdueLoan
    LoanRejections.NOT_WORKING -> LoanRejection.NotWorking
    LoanRejections.INCOME_TOO_LOW -> LoanRejection.IncomeTooLow
    LoanRejections.ACCOUNT_CLOSED -> LoanRejection.AccountClosed
    else -> null
}

private fun Long.bankDay(): LocalDate =
    Instant.fromEpochMilliseconds(this).toLocalDateTime(LoanSchedule.TIME_ZONE).date
