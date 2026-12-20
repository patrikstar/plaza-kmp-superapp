package io.github.patrikstar.plaza.feature.budget.domain

/** Budget's ADR-009 codes. A missing expense, category or Split group is `CommonErrorCodes.NOT_FOUND`. */
public object BudgetErrorCodes {
    /** An amount in another currency than the budget's: converting is the caller's job (the Split import does it). */
    public const val CURRENCY_MISMATCH: String = "budget.amount.currency_mismatch"

    /** Every selected Split expense or card payment is already in the budget. */
    public const val NOTHING_TO_IMPORT: String = "budget.import.nothing_to_import"
}
