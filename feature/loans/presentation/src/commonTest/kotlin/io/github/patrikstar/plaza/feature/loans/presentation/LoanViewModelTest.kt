package io.github.patrikstar.plaza.feature.loans.presentation

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus.Due
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus.Overdue
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus.Paid
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanDialog
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanIntent
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanPaymentStatusUi
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanStatusUi
import io.github.patrikstar.plaza.feature.loans.presentation.loan.LoanViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class LoanViewModelTest : MainDispatcherTest() {
    private val repository = FakeLoansRepository()
    private val route = LoansRoute.Loan("a")
    private val navigator = Navigator(Home).apply { navigate(route) }

    private fun viewModel(loan: Loan): LoanViewModel {
        become(loan)
        return LoanViewModel(route, repository, FakeMoneyFormatter, navigator)
    }

    private fun become(loan: Loan) {
        repository.mine.value = MyLoans(listOf(loan))
    }

    @Test
    fun aLoanOnScheduleShowsWhatIsNext() {
        val state = viewModel(loan(statuses = arrayOf(Paid))).state.value

        assertEquals(LoanStatusUi.OnSchedule, state.status)
        assertEquals("UAH 29900", state.owed)
        assertEquals(DateUi(2026, 12, 3), state.next?.on)
        assertNull(state.due)
        assertEquals(
            listOf(
                LoanPaymentStatusUi.Paid,
                LoanPaymentStatusUi.Next,
                LoanPaymentStatusUi.Planned,
                LoanPaymentStatusUi.Planned,
            ),
            state.payments.map { it.status },
        )
    }

    @Test
    fun everythingOverdueIsPaidAtOnce() {
        val viewModel = viewModel(loan(status = LoanStatus.Overdue, statuses = arrayOf(Overdue, Overdue)))
        assertEquals(LoanStatusUi.Overdue, viewModel.state.value.status)
        assertEquals("UAH 20000", viewModel.state.value.due)
        assertEquals(DateUi(2026, 11, 3), viewModel.state.value.next?.on)

        viewModel.onIntent(LoanIntent.PayDueClicked)
        repository.error = LoansErrorCodes.NOT_ENOUGH_MONEY
        viewModel.onIntent(LoanIntent.PayDueClicked)

        assertEquals(listOf("pay a", "pay a"), repository.requests)
        assertEquals(LoanDialog.NotEnoughMoney, viewModel.overlays.value.dialog)
    }

    @Test
    fun aPaymentOfTodayCanBeMadeByHand() {
        val viewModel = viewModel(loan(statuses = arrayOf(Paid, Due)))
        assertEquals(LoanStatusUi.DueToday, viewModel.state.value.status)
        assertEquals("UAH 10000", viewModel.state.value.due)

        become(loan(statuses = arrayOf(Paid, Paid)))
        viewModel.onIntent(LoanIntent.PayDueClicked)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun onlyTheConfirmedAmountIsPaidOff() {
        val viewModel = viewModel(loan())
        viewModel.onIntent(LoanIntent.PayOffClicked)
        assertEquals(LoanDialog.ConfirmPayOff("UAH 30000", isNew = false), viewModel.overlays.value.dialog)

        repository.error = LoansErrorCodes.AMOUNT_CHANGED
        repository.onRequest = { become(loan(payoff = uah(301_00))) }
        viewModel.onIntent(LoanIntent.PayOffConfirmed)
        assertEquals(LoanDialog.ConfirmPayOff("UAH 30100", isNew = true), viewModel.overlays.value.dialog)

        repository.error = null
        repository.onRequest = { become(loan(status = LoanStatus.Repaid, repaidOn = LocalDate(2026, 12, 29))) }
        viewModel.onIntent(LoanIntent.PayOffConfirmed)

        assertEquals(listOf("repay a 30000", "repay a 30100"), repository.requests)
        assertEquals(LoanStatusUi.Repaid, viewModel.state.value.status)
        assertEquals(DateUi(2026, 12, 29), viewModel.state.value.repaidOn)
        assertFalse(viewModel.state.value.canPayOff)
    }
}
