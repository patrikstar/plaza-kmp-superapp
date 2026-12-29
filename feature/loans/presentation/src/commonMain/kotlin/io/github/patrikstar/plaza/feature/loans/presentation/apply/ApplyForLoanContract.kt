package io.github.patrikstar.plaza.feature.loans.presentation.apply

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.LoanRejectionUi

/**
 * @property terms for the chosen currency.
 * @property cost follows the amount and the months; `null` while the amount can't be lent.
 * @property obstacle why nothing can be asked for in this currency now.
 * @property lastRejection the answer to the last application in this currency, when it was a no.
 * @property amountError shown from the first try to send on, and follows the typing after it, like the other errors.
 * @property isAmountOutOfLimits it is a number, but not one the [terms] allow.
 * @property repaid loans of any currency, the last one first.
 */
public data class ApplyForLoanUiState(
    val isLoading: Boolean = true,
    val currencies: List<String> = emptyList(),
    val currencyCode: String = "",
    val terms: LoanTermsUi? = null,
    val monthChoices: List<Int> = emptyList(),
    val months: Int = 0,
    val employment: LoanEmploymentUi? = null,
    val cost: LoanCostUi? = null,
    val obstacle: LoanObstacle? = null,
    val lastRejection: LastRejectionUi? = null,
    val amountError: AmountInputError? = null,
    val isAmountOutOfLimits: Boolean = false,
    val incomeError: AmountInputError? = null,
    val isEmploymentMissing: Boolean = false,
    val repaid: List<RepaidLoanItem> = emptyList(),
) {
    val canApply: Boolean get() = !isLoading && obstacle == null
}

/** @property rate a year (`24%`). [min] and [max] are formatted. */
public data class LoanTermsUi(val rate: String, val min: String, val max: String)

public enum class LoanObstacle {
    /** The money needs a current account in this currency. */
    NoAccount,

    /** One loan at a time in each currency. */
    LoanOpen,

    /** An application waits for an answer. */
    ApplicationOpen,
}

public data class LastRejectionUi(val reason: LoanRejectionUi, val sentOn: DateUi)

/** @property amount what was lent. */
public data class RepaidLoanItem(val id: String, val amount: String, val repaidOn: DateUi)

public enum class LoanEmploymentUi { Employed, SelfEmployed, Retired, Student, NotWorking }

public sealed interface ApplyForLoanIntent {
    public data class CurrencySelected(val currencyCode: String) : ApplyForLoanIntent
    public data class AmountChanged(val amount: String) : ApplyForLoanIntent
    public data class MonthsSelected(val months: Int) : ApplyForLoanIntent
    public data class IncomeChanged(val income: String) : ApplyForLoanIntent
    public data class EmploymentSelected(val employment: LoanEmploymentUi) : ApplyForLoanIntent

    /** To what is in the way: a new account, the loan or the application. */
    public data object ObstacleClicked : ApplyForLoanIntent
    public data object ApplyClicked : ApplyForLoanIntent
    public data class RepaidLoanClicked(val loanId: String) : ApplyForLoanIntent
    public data object BackClicked : ApplyForLoanIntent
}

public sealed interface ApplyForLoanEffect

public sealed interface ApplyForLoanDialog : ScreenDialog.FeatureDialog {
    /** The bank refused: something is in the way that this device didn't know of. The form shows it by now. */
    public data object NotPossibleNow : ApplyForLoanDialog
}
