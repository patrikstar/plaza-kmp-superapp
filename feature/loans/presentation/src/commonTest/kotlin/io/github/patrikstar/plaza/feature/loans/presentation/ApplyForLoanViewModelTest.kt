package io.github.patrikstar.plaza.feature.loans.presentation

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanRejection
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.domain.LoanEmployment
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanDialog
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanIntent
import io.github.patrikstar.plaza.feature.loans.presentation.apply.ApplyForLoanViewModel
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LastRejectionUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LoanEmploymentUi
import io.github.patrikstar.plaza.feature.loans.presentation.apply.LoanObstacle
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class ApplyForLoanViewModelTest : MainDispatcherTest() {
    private val repository = FakeLoansRepository()
    private val navigator = Navigator(Home).apply { navigate(LoansRoute.Apply) }

    private fun viewModel(vararg balances: Money = arrayOf(uah(0), eur(0))) =
        ApplyForLoanViewModel(repository, FakeAccounts(*balances), plainCost, FakeMoneyFormatter, navigator)

    private fun ApplyForLoanViewModel.fill() {
        onIntent(ApplyForLoanIntent.AmountChanged("60000"))
        onIntent(ApplyForLoanIntent.IncomeChanged("30000"))
        onIntent(ApplyForLoanIntent.EmploymentSelected(LoanEmploymentUi.SelfEmployed))
    }

    @Test
    fun theCostFollowsWhatIsAskedFor() {
        val viewModel = viewModel()
        assertNull(viewModel.state.value.cost)

        viewModel.onIntent(ApplyForLoanIntent.AmountChanged("60 000"))
        assertEquals(LoanCostUi("UAH 500000", "UAH 6000000"), viewModel.state.value.cost)
        viewModel.onIntent(ApplyForLoanIntent.MonthsSelected(6))
        assertEquals("UAH 1000000", viewModel.state.value.cost?.monthly)

        viewModel.onIntent(ApplyForLoanIntent.CurrencySelected("EUR"))
        assertNull(viewModel.state.value.cost, "More than the bank lends in euros")
        assertEquals("9%", viewModel.state.value.terms?.rate)
    }

    @Test
    fun anApplicationIsSentAndItsAnswerWaitedFor() {
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.onIntent(ApplyForLoanIntent.ApplyClicked)

        val (id, draft) = repository.drafts.single()
        assertEquals(
            listOf<Any>(uah(60_000_00), 12, uah(30_000_00), LoanEmployment.SelfEmployed),
            listOf(draft.amount, draft.months, draft.income, draft.employment),
        )
        assertEquals(listOf(Home, LoansRoute.Application(id.value)), navigator.backStack.value)
    }

    @Test
    fun mistakesShowFromTheFirstTryOn() {
        val viewModel = viewModel()
        viewModel.onIntent(ApplyForLoanIntent.AmountChanged("100"))
        assertFalse(viewModel.state.value.isAmountOutOfLimits)

        viewModel.onIntent(ApplyForLoanIntent.ApplyClicked)
        with(viewModel.state.value) {
            assertTrue(isAmountOutOfLimits)
            assertNull(amountError)
            assertEquals(AmountInputError.Required, incomeError)
            assertTrue(isEmploymentMissing)
        }
        viewModel.onIntent(ApplyForLoanIntent.AmountChanged(""))
        assertEquals(AmountInputError.Required, viewModel.state.value.amountError)

        viewModel.fill()
        with(viewModel.state.value) { assertTrue(!isAmountOutOfLimits && amountError == null && incomeError == null) }
        assertTrue(repository.drafts.isEmpty())
    }

    /** An application whose answer was lost isn't sent twice, but another one is another one. */
    @Test
    fun theSameApplicationKeepsItsId() {
        repository.error = ClientErrorCodes.NO_CONNECTION
        val viewModel = viewModel()
        viewModel.fill()
        repeat(2) { viewModel.onIntent(ApplyForLoanIntent.ApplyClicked) }
        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        viewModel.onIntent(ApplyForLoanIntent.MonthsSelected(24))
        viewModel.onIntent(ApplyForLoanIntent.ApplyClicked)

        val (first, again, other) = repository.drafts.map { it.first }
        assertEquals(first, again)
        assertNotEquals(first, other)
        assertEquals(LoansRoute.Apply, navigator.current)
    }

    @Test
    fun itStartsWithACurrencyThatIsFree() {
        repository.mine.value = MyLoans(listOf(loan()), listOf(application(state = LoanApplicationState.Approved)))
        val viewModel = viewModel()
        assertEquals("EUR", viewModel.state.value.currencyCode)
        assertTrue(viewModel.state.value.canApply)
    }

    @Test
    fun whatIsInTheWayLeadsOn() {
        fun check(viewModel: ApplyForLoanViewModel, currency: String, obstacle: LoanObstacle, route: Route) {
            viewModel.onIntent(ApplyForLoanIntent.CurrencySelected(currency))
            assertEquals(obstacle, viewModel.state.value.obstacle)
            viewModel.onIntent(ApplyForLoanIntent.ApplyClicked)
            assertTrue(repository.drafts.isEmpty())
            viewModel.onIntent(ApplyForLoanIntent.ObstacleClicked)
            assertEquals(route, navigator.current)
        }
        repository.mine.value = MyLoans(
            listOf(loan("loan")),
            listOf(application("loan", state = LoanApplicationState.Approved), application("new", eur(500_00))),
        )
        check(viewModel(), "UAH", LoanObstacle.LoanOpen, LoansRoute.Loan("loan"))
        check(viewModel(), "EUR", LoanObstacle.ApplicationOpen, LoansRoute.Application("new"))
        check(viewModel(uah(0)), "EUR", LoanObstacle.NoAccount, AccountsRoute.OpenAccount)
    }

    @Test
    fun aRefusalSaysThatSomethingIsInTheWay() {
        repository.error = LoansErrorCodes.ALREADY_OPEN
        repository.onRequest = { repository.mine.value = MyLoans(applications = listOf(application())) }
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.onIntent(ApplyForLoanIntent.ApplyClicked)

        assertEquals(ApplyForLoanDialog.NotPossibleNow, viewModel.overlays.value.dialog)
        assertEquals(LoanObstacle.ApplicationOpen, viewModel.state.value.obstacle)
    }

    @Test
    fun whatWasBeforeIsShown() {
        val rejected = LoanApplicationState.Rejected(LoanRejection.IncomeTooLow)
        repository.mine.value = MyLoans(
            loans = listOf(
                loan("old", LoanStatus.Repaid, repaidOn = LocalDate(2026, 3, 1)),
                loan("newer", LoanStatus.Repaid, repaidOn = LocalDate(2026, 9, 1)),
            ),
            applications = listOf(application(state = rejected)),
        )
        val viewModel = viewModel()

        assertEquals(listOf("newer", "old"), viewModel.state.value.repaid.map { it.id })
        assertEquals(
            LastRejectionUi(LoanRejectionUi.IncomeTooLow, DateUi(2026, 12, 29)),
            viewModel.state.value.lastRejection,
        )
        assertTrue(viewModel.state.value.canApply)
        viewModel.onIntent(ApplyForLoanIntent.CurrencySelected("EUR"))
        assertNull(viewModel.state.value.lastRejection)
        viewModel.onIntent(ApplyForLoanIntent.RepaidLoanClicked("old"))
        assertEquals(LoansRoute.Loan("old"), navigator.current)
    }
}
