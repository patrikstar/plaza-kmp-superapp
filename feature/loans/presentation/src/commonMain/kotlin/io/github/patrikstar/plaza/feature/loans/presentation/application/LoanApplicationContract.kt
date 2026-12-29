package io.github.patrikstar.plaza.feature.loans.presentation.application

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanRejectionUi

/**
 * @property amount what I asked for, formatted.
 * @property cost of [amount], only until the bank answers: it may have lent less.
 * @property rate a year (`24%`).
 * @property answer `null` only while loading.
 */
public data class LoanApplicationUiState(
    val isLoading: Boolean = true,
    val amount: String = "",
    val months: Int = 0,
    val rate: String = "",
    val cost: LoanCostUi? = null,
    val sentOn: DateUi? = null,
    val answer: LoanAnswerUi? = null,
)

public sealed interface LoanAnswerUi {
    /** The bank hasn't decided yet; its answer shows by itself. */
    public data object Pending : LoanAnswerUi

    /** The money is on the account. */
    public data object Approved : LoanAnswerUi

    /** @property endsOn the last day to answer. */
    public data class Offer(val amount: String, val cost: LoanCostUi, val endsOn: DateUi) : LoanAnswerUi

    public data class Rejected(val reason: LoanRejectionUi) : LoanAnswerUi

    public data object Declined : LoanAnswerUi

    public data object Expired : LoanAnswerUi
}

public sealed interface LoanApplicationIntent {
    public data object AcceptClicked : LoanApplicationIntent

    /** Asks first. */
    public data object DeclineClicked : LoanApplicationIntent
    public data object DeclineConfirmed : LoanApplicationIntent
    public data object OpenLoanClicked : LoanApplicationIntent
    public data object ApplyAgainClicked : LoanApplicationIntent
    public data object BackClicked : LoanApplicationIntent
}

public sealed interface LoanApplicationEffect

public sealed interface LoanApplicationDialog : ScreenDialog.FeatureDialog {
    public data object ConfirmDecline : LoanApplicationDialog

    /** It was answered on another device, or is over. */
    public data object OfferGone : LoanApplicationDialog

    /** Another loan has to be paid first. */
    public data object OverdueLoan : LoanApplicationDialog

    /** The account the money was for is closed. */
    public data object NoAccount : LoanApplicationDialog
}
