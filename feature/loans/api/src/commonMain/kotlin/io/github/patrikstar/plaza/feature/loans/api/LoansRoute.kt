package io.github.patrikstar.plaza.feature.loans.api

import io.github.patrikstar.plaza.core.navigation.Route

/**
 * The screens of loans. Here and not in `presentation`: the main screen opens them (ADR-055).
 *
 * Public and sealed, so SKIE makes an exhaustive Swift enum and a new screen without a view breaks the Swift build
 * (ADR-008).
 */
public sealed interface LoansRoute : Route {
    /** Asking for a new loan; the repaid ones are at its end. */
    public data object Apply : LoansRoute

    /** What became of an application, and the bank's offer. */
    public data class Application(val applicationId: String) : LoansRoute

    /** What is owed, and every payment. */
    public data class Loan(val loanId: String) : LoansRoute
}
