package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.LoansRules

internal sealed interface LoanAnswer {
    data object Approved : LoanAnswer

    /** Not what was asked for, but this much. */
    data class Offer(val amountMinor: Long) : LoanAnswer

    /** @property reason one of [LoanRejections]. */
    data class Rejected(val reason: String) : LoanAnswer
}

/**
 * The bank's answer follows from these rules alone, so every one of them can be had on purpose (ADR-055).
 *
 * @param otherPaymentsMinor what all other loans take in a month, in the currency of the [application].
 */
internal fun answerTo(
    application: LoanApplication,
    income: Income,
    terms: LoanTerms,
    otherPaymentsMinor: Long,
    hasOverdueLoan: Boolean,
): LoanAnswer {
    if (hasOverdueLoan) return LoanAnswer.Rejected(LoanRejections.OVERDUE_LOAN)
    if (income.employment == LoanEmployments.NOT_WORKING) return LoanAnswer.Rejected(LoanRejections.NOT_WORKING)
    val affordable = income.monthlyMinor * LoansRules.MAX_SHARE_OF_INCOME / 100 - otherPaymentsMinor

    fun fits(amountMinor: Long) =
        LoanSchedule.paymentMinor(amountMinor, application.rateBasisPoints, application.months) <= affordable

    if (fits(application.amountMinor)) return LoanAnswer.Approved
    // The payment grows with the amount, so the biggest number of steps that fits is found by halving.
    var fitting = 0L
    var tooMany = application.amountMinor / terms.offerStepMinor + 1
    while (tooMany - fitting > 1) {
        val steps = fitting + (tooMany - fitting) / 2
        if (fits(steps * terms.offerStepMinor)) fitting = steps else tooMany = steps
    }
    val offer = fitting * terms.offerStepMinor
    return if (offer >= terms.minMinor) LoanAnswer.Offer(offer) else LoanAnswer.Rejected(LoanRejections.INCOME_TOO_LOW)
}
