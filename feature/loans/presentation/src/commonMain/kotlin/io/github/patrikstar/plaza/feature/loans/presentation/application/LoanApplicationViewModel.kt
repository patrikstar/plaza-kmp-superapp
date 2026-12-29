package io.github.patrikstar.plaza.feature.loans.presentation.application

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.rateText
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.loans.api.LoanApplication
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.domain.CalculateLoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import io.github.patrikstar.plaza.feature.loans.presentation.LoanCostUi
import io.github.patrikstar.plaza.feature.loans.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

/** The bank's answer to an application, as soon as it is there, and mine to its offer (ADR-055). */
public class LoanApplicationViewModel internal constructor(
    @InjectedParam route: LoansRoute.Application,
    private val repository: LoansRepository,
    private val calculateCost: CalculateLoanCost,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<LoanApplicationUiState, LoanApplicationIntent, LoanApplicationEffect>(LoanApplicationUiState()) {

    private val id = LoanId(route.applicationId)
    private var isWorking = false

    init {
        repository.observeLoans()
            .map { mine -> mine.applications.firstOrNull { it.id == id } }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { application ->
                    if (application == null) {
                        showNotFound()
                    } else {
                        // It was sent a moment ago, and the server's answer brought it only now.
                        dismiss<ScreenDialog.NotFound>()
                        show(application)
                    }
                },
            )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: LoanApplicationIntent) {
        when (intent) {
            LoanApplicationIntent.AcceptClicked -> answer { repository.acceptOffer(id) }
            LoanApplicationIntent.DeclineClicked -> showDialog(LoanApplicationDialog.ConfirmDecline)
            LoanApplicationIntent.DeclineConfirmed -> {
                dismiss<LoanApplicationDialog.ConfirmDecline>()
                answer { repository.declineOffer(id) }
            }
            LoanApplicationIntent.OpenLoanClicked -> navigator.replaceCurrent(LoansRoute.Loan(id.value))
            LoanApplicationIntent.ApplyAgainClicked -> navigator.replaceCurrent(LoansRoute.Apply)
            LoanApplicationIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(application: LoanApplication) = reduce {
        copy(
            isLoading = false,
            amount = moneyFormatter.formatAbsolute(application.amount),
            months = application.months,
            rate = rateText(application.rateBasisPoints),
            cost = application.takeIf { it.state == LoanApplicationState.Pending }?.run { costOf(amount) },
            sentOn = application.sentOn.toUi(),
            answer = when (val state = application.state) {
                LoanApplicationState.Pending -> LoanAnswerUi.Pending
                LoanApplicationState.Approved -> LoanAnswerUi.Approved
                is LoanApplicationState.Offered -> LoanAnswerUi.Offer(
                    amount = moneyFormatter.formatAbsolute(state.amount),
                    cost = application.costOf(state.amount),
                    endsOn = state.endsOn.toUi(),
                )
                is LoanApplicationState.Rejected -> LoanAnswerUi.Rejected(state.reason.toUi())
                LoanApplicationState.Declined -> LoanAnswerUi.Declined
                LoanApplicationState.Expired -> LoanAnswerUi.Expired
            },
        )
    }

    private fun LoanApplication.costOf(amount: Money): LoanCostUi =
        calculateCost(amount, rateBasisPoints, months).toUi(moneyFormatter)

    /** The page shows what has become of it by itself. */
    private fun answer(request: suspend () -> Outcome<Unit>) {
        if (isWorking || currentState.answer !is LoanAnswerUi.Offer) return
        isWorking = true
        launchWithLoading {
            try {
                request().onError { error ->
                    when (error.code) {
                        LoansErrorCodes.OFFER_GONE -> showDialog(LoanApplicationDialog.OfferGone)
                        LoansErrorCodes.OVERDUE -> showDialog(LoanApplicationDialog.OverdueLoan)
                        LoansErrorCodes.CURRENT_REQUIRED -> showDialog(LoanApplicationDialog.NoAccount)
                        else -> showError(error)
                    }
                }
            } finally {
                isWorking = false
            }
        }
    }
}
