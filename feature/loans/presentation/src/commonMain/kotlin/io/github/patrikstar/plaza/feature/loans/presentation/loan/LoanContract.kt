package io.github.patrikstar.plaza.feature.loans.presentation.loan

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.DateUi

/**
 * Amounts are formatted.
 *
 * @property amount what was lent.
 * @property owed what is left of it.
 * @property rate a year (`24%`).
 * @property next the oldest payment that isn't made; `null` once the loan is repaid.
 * @property due everything that should have been paid by now; `null` when there is nothing.
 * @property payoff what paying everything back now takes.
 */
public data class LoanUiState(
    val isLoading: Boolean = true,
    val status: LoanStatusUi = LoanStatusUi.OnSchedule,
    val amount: String = "",
    val owed: String = "",
    val rate: String = "",
    val startedOn: DateUi? = null,
    val next: LoanPaymentItem? = null,
    val due: String? = null,
    val payoff: String = "",
    val payments: List<LoanPaymentItem> = emptyList(),
    val repaidOn: DateUi? = null,
) {
    val canPayOff: Boolean get() = !isLoading && status != LoanStatusUi.Repaid
}

public enum class LoanStatusUi {
    OnSchedule,

    /** A payment is due today, and the account has too little for it. */
    DueToday,
    Overdue,
    Repaid,
}

/** @property number from 1. @property on the day it is due, or was paid. */
public data class LoanPaymentItem(
    val number: Int,
    val on: DateUi,
    val amount: String,
    val status: LoanPaymentStatusUi,
)

public enum class LoanPaymentStatusUi { Planned, Next, DueToday, Overdue, Paid }

public sealed interface LoanIntent {
    /** Everything that is due. */
    public data object PayDueClicked : LoanIntent

    /** Asks first. */
    public data object PayOffClicked : LoanIntent
    public data object PayOffConfirmed : LoanIntent
    public data object BackClicked : LoanIntent
}

public sealed interface LoanEffect

public sealed interface LoanDialog : ScreenDialog.FeatureDialog {
    /** @property isNew the amount isn't the one that was confirmed a moment ago: another day has begun, or a payment was made. */
    public data class ConfirmPayOff(val amount: String, val isNew: Boolean) : LoanDialog

    public data object NotEnoughMoney : LoanDialog
}
