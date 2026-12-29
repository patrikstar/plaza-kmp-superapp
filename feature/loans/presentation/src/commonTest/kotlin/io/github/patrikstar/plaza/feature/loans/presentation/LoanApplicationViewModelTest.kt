package io.github.patrikstar.plaza.feature.loans.presentation

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanRejection
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanAnswerUi
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationDialog
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationIntent
import io.github.patrikstar.plaza.feature.loans.presentation.application.LoanApplicationViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class LoanApplicationViewModelTest : MainDispatcherTest() {
    private val repository = FakeLoansRepository(MyLoans(applications = listOf(application())))
    private val route = LoansRoute.Application("a")
    private val navigator = Navigator(Home).apply { navigate(route) }
    private val offered = LoanApplicationState.Offered(uah(24_000_00), endsOn = LocalDate(2027, 1, 5))

    private fun viewModel() =
        LoanApplicationViewModel(route, repository, plainCost, FakeMoneyFormatter, navigator)

    private fun become(state: LoanApplicationState) {
        repository.mine.value = MyLoans(applications = listOf(application(state = state)))
    }

    @Test
    fun theAnswerShowsByItself() {
        val viewModel = viewModel()
        assertEquals(LoanAnswerUi.Pending, viewModel.state.value.answer)
        assertEquals("UAH 6000000" to "24%", viewModel.state.value.let { it.amount to it.rate })
        assertEquals(LoanCostUi("UAH 500000", "UAH 6000000"), viewModel.state.value.cost)

        become(LoanApplicationState.Rejected(LoanRejection.NotWorking))
        assertEquals(LoanAnswerUi.Rejected(LoanRejectionUi.NotWorking), viewModel.state.value.answer)
        become(offered)
        assertEquals(
            LoanAnswerUi.Offer("UAH 2400000", LoanCostUi("UAH 200000", "UAH 2400000"), DateUi(2027, 1, 5)),
            viewModel.state.value.answer,
        )
        become(LoanApplicationState.Approved)
        assertEquals(LoanAnswerUi.Approved, viewModel.state.value.answer)
        assertNull(viewModel.state.value.cost, "The bank may have lent less")

        viewModel.onIntent(LoanApplicationIntent.OpenLoanClicked)
        assertEquals(listOf(Home, LoansRoute.Loan("a")), navigator.backStack.value)
    }

    @Test
    fun anOfferIsAnswered() {
        become(offered)
        val viewModel = viewModel()

        viewModel.onIntent(LoanApplicationIntent.DeclineClicked)
        assertEquals(LoanApplicationDialog.ConfirmDecline, viewModel.overlays.value.dialog)
        assertTrue(repository.requests.isEmpty())
        viewModel.onIntent(LoanApplicationIntent.DeclineConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        viewModel.onIntent(LoanApplicationIntent.AcceptClicked)

        assertEquals(listOf("decline a", "accept a"), repository.requests)
    }

    @Test
    fun aRefusalSaysWhy() {
        become(offered)
        val viewModel = viewModel()
        listOf(
            LoansErrorCodes.OFFER_GONE to LoanApplicationDialog.OfferGone,
            LoansErrorCodes.OVERDUE to LoanApplicationDialog.OverdueLoan,
            LoansErrorCodes.CURRENT_REQUIRED to LoanApplicationDialog.NoAccount,
        ).forEach { (code, dialog) ->
            repository.error = code
            viewModel.onIntent(LoanApplicationIntent.AcceptClicked)
            assertEquals(dialog, viewModel.overlays.value.dialog)
            viewModel.onDialogDismissed(dialog)
        }
    }

    @Test
    fun oneThatComesLateIsStillFound() {
        repository.mine.value = MyLoans()
        val viewModel = viewModel()
        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)

        become(LoanApplicationState.Pending)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(LoanAnswerUi.Pending, viewModel.state.value.answer)
    }
}
