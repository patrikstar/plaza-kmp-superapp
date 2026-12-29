package io.github.patrikstar.plaza.feature.loans.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.loans.api.LoanRejection
import io.github.patrikstar.plaza.feature.loans.domain.LoanCost

/** Formatted: every month, and all payments together. */
public data class LoanCostUi(val monthly: String, val total: String)

/** Why the bank has said no. */
public enum class LoanRejectionUi {
    OverdueLoan,
    NotWorking,
    IncomeTooLow,
    AccountClosed,

    /** A reason this version doesn't know. */
    Other,
}

internal fun LoanCost.toUi(formatter: MoneyFormatter) =
    LoanCostUi(monthly = formatter.formatAbsolute(monthly), total = formatter.formatAbsolute(total))

internal fun LoanRejection?.toUi(): LoanRejectionUi = when (this) {
    LoanRejection.OverdueLoan -> LoanRejectionUi.OverdueLoan
    LoanRejection.NotWorking -> LoanRejectionUi.NotWorking
    LoanRejection.IncomeTooLow -> LoanRejectionUi.IncomeTooLow
    LoanRejection.AccountClosed -> LoanRejectionUi.AccountClosed
    null -> LoanRejectionUi.Other
}
