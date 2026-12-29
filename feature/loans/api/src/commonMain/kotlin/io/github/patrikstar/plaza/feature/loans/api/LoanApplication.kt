package io.github.patrikstar.plaza.feature.loans.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate

/**
 * @property amount what I asked for.
 * @property rateBasisPoints a year, in hundredths of a percent.
 * @property sentOn the bank's day.
 */
public data class LoanApplication(
    val id: LoanId,
    val amount: Money,
    val months: Int,
    val rateBasisPoints: Int,
    val sentOn: LocalDate,
    val state: LoanApplicationState,
) {
    val isOpen: Boolean
        get() = state == LoanApplicationState.Pending || state is LoanApplicationState.Offered
}

public sealed interface LoanApplicationState {
    /** The bank hasn't answered yet. */
    public data object Pending : LoanApplicationState

    /** The money is on the account; there is a loan with the same id. */
    public data object Approved : LoanApplicationState

    /** The bank would lend only this [amount]. @property endsOn the last day to answer. */
    public data class Offered(val amount: Money, val endsOn: LocalDate) : LoanApplicationState

    /** @property reason `null` for a reason of a newer server. */
    public data class Rejected(val reason: LoanRejection?) : LoanApplicationState

    /** I said no to the offer. */
    public data object Declined : LoanApplicationState

    /** The offer is over. */
    public data object Expired : LoanApplicationState
}

public enum class LoanRejection {
    /** A payment of another loan is overdue. */
    OverdueLoan,
    NotWorking,

    /** Even the smallest loan would take too much of it. */
    IncomeTooLow,

    /** The account in this currency was closed in the meantime. */
    AccountClosed,
}
