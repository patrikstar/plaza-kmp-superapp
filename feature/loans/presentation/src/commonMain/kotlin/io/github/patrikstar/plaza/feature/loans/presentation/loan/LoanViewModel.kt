package io.github.patrikstar.plaza.feature.loans.presentation.loan

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.rateText
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoanPayment
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

/** What is owed, every payment, and paying it back (ADR-055). */
public class LoanViewModel internal constructor(
    @InjectedParam route: LoansRoute.Loan,
    private val repository: LoansRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<LoanUiState, LoanIntent, LoanEffect>(LoanUiState()) {

    private val id = LoanId(route.loanId)
    private var loan: Loan? = null

    /** What the dialog has asked about: only this much is ever taken. */
    private var askedPayoff: Money? = null
    private var isWorking = false

    init {
        repository.observeLoans()
            .map { mine -> mine.loans.firstOrNull { it.id == id } }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { loan ->
                    if (loan == null) {
                        showNotFound()
                    } else {
                        // It was approved a moment ago, and the server's answer brought it only now.
                        dismiss<ScreenDialog.NotFound>()
                        show(loan)
                    }
                },
            )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: LoanIntent) {
        when (intent) {
            LoanIntent.PayDueClicked -> if (currentState.due != null) pay { repository.payDue(id) }
            LoanIntent.PayOffClicked -> if (currentState.canPayOff) askToPayOff(isNew = false)
            LoanIntent.PayOffConfirmed -> {
                dismiss<LoanDialog.ConfirmPayOff>()
                askedPayoff?.let { payoff -> pay { repository.repay(id, payoff) } }
            }
            LoanIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(loan: Loan) {
        this.loan = loan
        val next = loan.nextPayment
        reduce {
            copy(
                isLoading = false,
                status = when {
                    loan.status == LoanStatus.Repaid -> LoanStatusUi.Repaid
                    loan.status == LoanStatus.Overdue -> LoanStatusUi.Overdue
                    next?.status == LoanPaymentStatus.Due -> LoanStatusUi.DueToday
                    else -> LoanStatusUi.OnSchedule
                },
                amount = moneyFormatter.formatAbsolute(loan.amount),
                owed = moneyFormatter.formatAbsolute(loan.owed),
                rate = rateText(loan.rateBasisPoints),
                startedOn = loan.startedOn.toUi(),
                next = next?.toItem(isNext = true),
                due = loan.due?.let(moneyFormatter::formatAbsolute),
                payoff = moneyFormatter.formatAbsolute(loan.payoff),
                payments = loan.payments.map { it.toItem(isNext = it == next) },
                repaidOn = loan.repaidOn?.toUi(),
            )
        }
    }

    private fun LoanPayment.toItem(isNext: Boolean) = LoanPaymentItem(
        number = number,
        on = (paidOn ?: dueOn).toUi(),
        amount = moneyFormatter.formatAbsolute(amount),
        status = when (status) {
            LoanPaymentStatus.Planned -> if (isNext) LoanPaymentStatusUi.Next else LoanPaymentStatusUi.Planned
            LoanPaymentStatus.Due -> LoanPaymentStatusUi.DueToday
            LoanPaymentStatus.Overdue -> LoanPaymentStatusUi.Overdue
            LoanPaymentStatus.Paid -> LoanPaymentStatusUi.Paid
        },
    )

    private fun askToPayOff(isNew: Boolean) {
        val payoff = loan?.payoff ?: return
        askedPayoff = payoff
        showDialog(LoanDialog.ConfirmPayOff(moneyFormatter.formatAbsolute(payoff), isNew))
    }

    private fun pay(request: suspend () -> Outcome<Unit>) {
        if (isWorking) return
        isWorking = true
        launchWithLoading {
            try {
                request().onError { error ->
                    when (error.code) {
                        LoansErrorCodes.NOT_ENOUGH_MONEY -> showDialog(LoanDialog.NotEnoughMoney)
                        LoansErrorCodes.AMOUNT_CHANGED -> askAgain()
                        else -> showError(error)
                    }
                }
            } finally {
                isWorking = false
            }
        }
    }

    /** The new amount is on the device already, but maybe not on the screen yet. */
    private suspend fun askAgain() {
        repository.observeKnown().first().loans.firstOrNull { it.id == id }?.let(::show)
        if (currentState.canPayOff) askToPayOff(isNew = true)
    }
}
