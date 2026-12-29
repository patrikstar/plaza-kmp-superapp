package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.RefreshError
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.auth.api.SignedInUserSource
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeAccounts
import io.github.patrikstar.plaza.feature.banking.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.feature.banking.presentation.testing.VISA
import io.github.patrikstar.plaza.feature.banking.presentation.testing.transaction
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanApplication
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoanPayment
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.LoansSource
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelTest : MainDispatcherTest() {

    private val repository = FakeAccounts()
    private val loans = MutableStateFlow(MyLoans())
    private val navigator = Navigator(BankingRoute.Overview)

    private val identity = MutableStateFlow(IdentityStatus.Confirmed)
    private val userName = MutableStateFlow<String?>("Olena Koval")
    private var loansRefresh: Outcome<Unit> = Outcome.Success(Unit)
    private val refreshed = mutableListOf<String>()
    private var hour = 9
    private var checksOpened = 0
    private var profileOpened = 0

    private fun viewModel(
        status: Flow<IdentityStatus> = identity,
        miniApps: List<MiniApp> = listOf(FakeMiniApp("split", order = 10)),
        badges: List<MiniAppBadge> = emptyList(),
    ) = OverviewViewModel(
        repository,
        object : LoansSource {
            override fun observeKnown() = loans

            override suspend fun refresh() = loansRefresh.also { refreshed += "loans" }
        },
        object : IdentityStatusSource {
            override val status = status

            override suspend fun refresh() = Outcome.Success(Unit).also { refreshed += "identity" }
        },
        object : SignedInUserSource {
            override val name = userName
        },
        miniApps,
        badges,
        FakeMoneyFormatter,
        { TODAY },
        { LocalTime(hour, 0) },
        navigator,
        openIdentityCheck = { checksOpened++ },
        openProfile = { profileOpened++ },
    )

    @Test
    fun accountsComeFirstThenCardsEachWithTheWayToOneMore() {
        val state = viewModel().state.value

        assertEquals(
            listOf("account-everyday", "account-travel", "account-savings", "open-account", "card-visa", "issue-card"),
            state.slides.map { it.key },
        )
        val account = state.accounts.first()
        assertEquals(
            listOf("Everyday", "UA90 … 6789", "UAH 1000000"),
            listOf(account.name, account.iban, account.balance),
        )
        val card = state.cards.single()
        assertEquals(listOf("•••• 1111", "•••", "08/29"), listOf(card.face.number, card.face.cvv, card.face.expiry))
        assertEquals(listOf("everyday", "Everyday", "UAH"), listOf(card.accountId, card.accountName, card.currencyCode))
        assertTrue(state.canTransfer)
    }

    @Test
    fun aPullRefreshesEveryPartAndSaysWhenOneFailed() = runTest {
        loansRefresh = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = viewModel()
        val before = viewModel.state.value

        viewModel.onRefresh()
        advanceUntilIdle()

        assertEquals(1, repository.refreshes)
        assertEquals(listOf("loans", "identity"), refreshed)
        assertEquals(RefreshError(ClientErrorCodes.NO_CONNECTION), viewModel.overlays.value.refreshError)
        assertFalse(viewModel.overlays.value.isRefreshing)
        assertEquals(before, viewModel.state.value)
    }

    @Test
    fun savingsAreNoSlidesAndOpenTheirHistory() {
        repository.accounts.value = listOf(EVERYDAY)
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.canOpenSavings)
        assertFalse(viewModel.state.value.canTransfer)
        viewModel.onIntent(OverviewIntent.OpenSavingsClicked)
        assertEquals(AccountsRoute.OpenSavings, navigator.current)

        val account = BankAccount(AccountId("piggy"), "Piggy bank", "UA21", uah(5_00), kind = AccountKind.Savings)
        repository.savings.value = listOf(SavingsAccount(account, 1000, uah(0), LocalDate(2027, 1, 1)))

        val state = viewModel.state.value
        assertEquals(listOf(SavingsItem("piggy", "Piggy bank", "10%", "UAH 500")), state.savings)
        assertFalse(state.canOpenSavings)
        assertTrue(state.canTransfer)
        assertEquals(1, state.accounts.size)
        viewModel.onIntent(OverviewIntent.SavingsClicked("piggy"))
        assertEquals(AccountsRoute.AccountHistory("piggy"), navigator.current)
    }

    @Test
    fun loansSayWhatIsToBePaidAndOpenTheirPage() {
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.canGetLoan)
        viewModel.onIntent(OverviewIntent.GetLoanClicked)
        assertEquals(LoansRoute.Apply, navigator.current)

        loans.value = MyLoans(
            loans = listOf(
                loan("late", LoanStatus.Overdue, LoanPaymentStatus.Overdue, LoanPaymentStatus.Overdue),
                loan("today", LoanStatus.Active, LoanPaymentStatus.Paid, LoanPaymentStatus.Due),
                loan("fine", LoanStatus.Active, LoanPaymentStatus.Paid, LoanPaymentStatus.Planned),
                loan("done", LoanStatus.Repaid, LoanPaymentStatus.Paid, LoanPaymentStatus.Paid),
            ),
        )
        assertEquals(
            listOf(
                LoanItem("late", "UAH 19000", "UAH 20000", DateUi(2026, 11, 20), LoanItemStatus.Overdue),
                LoanItem("today", "UAH 19000", "UAH 10000", DateUi(2026, 12, 20), LoanItemStatus.DueToday),
                LoanItem("fine", "UAH 19000", "UAH 10000", DateUi(2026, 12, 20), LoanItemStatus.OnSchedule),
            ),
            viewModel.state.value.loans,
        )
        viewModel.onIntent(OverviewIntent.LoanClicked("late"))
        assertEquals(LoansRoute.Loan("late"), navigator.current)
    }

    @Test
    fun applicationsStayUntilTheyAreAnswered() {
        fun application(id: String, state: LoanApplicationState) =
            LoanApplication(LoanId(id), uah(500_00), 12, 2_400, TODAY, state)
        loans.value = MyLoans(
            applications = listOf(
                application("new", LoanApplicationState.Pending),
                application("offer", LoanApplicationState.Offered(uah(300_00), TODAY)),
                application("no", LoanApplicationState.Rejected(null)),
            ),
        )
        val viewModel = viewModel()

        assertEquals(
            listOf(
                LoanApplicationItem("new", "UAH 50000", isOffer = false),
                LoanApplicationItem("offer", "UAH 30000", isOffer = true),
            ),
            viewModel.state.value.loanApplications,
        )
        viewModel.onIntent(OverviewIntent.LoanApplicationClicked("offer"))
        assertEquals(LoansRoute.Application("offer"), navigator.current)
    }

    @Test
    fun anAccountNeedsNoCard() {
        repository.cards.value = emptyList()
        val viewModel = viewModel()

        assertEquals(emptyList(), viewModel.state.value.cards)
        viewModel.onIntent(OverviewIntent.SlideClicked("issue-card"))
        assertEquals(AccountsRoute.IssueCard, navigator.current)
    }

    @Test
    fun withoutAccountsThereIsNoWayToACard() {
        repository.accounts.value = emptyList()
        repository.cards.value = emptyList()

        assertFalse(OverviewSlide.IssueCard in viewModel().state.value.slides)
    }

    @Test
    fun cardsAreInTheOrderOfTheirAccounts() {
        repository.cards.value = listOf(VISA.copy(id = CardId("travel-card"), accountId = TRAVEL.id), VISA)

        assertEquals(listOf("card-visa", "card-travel-card"), viewModel().state.value.cards.map { it.key })
    }

    @Test
    fun closedAccountsAreNoSlidesButThereIsAWayToThem() {
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.hasClosedAccounts)

        repository.accounts.value = emptyList()
        repository.closedAccounts.value = listOf(EVERYDAY.copy(balance = uah(0), closedOn = TODAY))

        val state = viewModel.state.value
        assertTrue(state.isEmpty && state.hasClosedAccounts)
        viewModel.onIntent(OverviewIntent.ClosedAccountsClicked)
        assertEquals(AccountsRoute.ClosedAccounts, navigator.current)
    }

    @Test
    fun greetsTheUserByFirstName() {
        val viewModel = viewModel()
        assertEquals("Olena Koval", viewModel.state.value.userName)
        assertEquals("Olena", viewModel.state.value.firstName)

        // The name stays while the bank's data changes, and while signing out leaves the screen.
        repository.cards.value = emptyList()
        userName.value = null

        assertEquals("Olena", viewModel.state.value.firstName)
    }

    @Test
    fun theGreetingFollowsTheTimeWhenTheScreenIsBack() {
        val greetings = listOf(4, 5, 11, 12, 17, 18).map {
            hour = it
            viewModel().state.value.partOfDay
        }
        assertEquals(
            listOf(
                PartOfDay.Evening,
                PartOfDay.Morning,
                PartOfDay.Morning,
                PartOfDay.Afternoon,
                PartOfDay.Afternoon,
                PartOfDay.Evening,
            ),
            greetings,
        )

        hour = 9
        val viewModel = viewModel()
        hour = 20
        viewModel.onIntent(OverviewIntent.Resumed)

        assertEquals(PartOfDay.Evening, viewModel.state.value.partOfDay)
    }

    @Test
    fun aChangeShowsAtOnce() {
        val viewModel = viewModel()

        repository.cards.value = listOf(VISA.copy(isFrozen = true))

        assertTrue(viewModel.state.value.cards.single().face.isFrozen)
    }

    @Test
    fun aSlideOpensWhatItShows() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.SlideClicked("card-visa"))
        assertEquals(AccountsRoute.CardDetails("visa"), navigator.current)

        viewModel.onIntent(OverviewIntent.SlideClicked("account-savings"))
        assertEquals(AccountsRoute.AccountHistory("savings"), navigator.current)

        viewModel.onIntent(OverviewIntent.SlideClicked("open-account"))
        assertEquals(AccountsRoute.OpenAccount, navigator.current)
    }

    @Test
    fun transferAndSendStartFromTheAccountInFront() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.TransferClicked("travel"))
        assertEquals(TransfersRoute.BetweenAccounts("travel"), navigator.current)

        viewModel.onIntent(OverviewIntent.SendClicked("travel"))
        assertEquals(TransfersRoute.SendMoney(fromAccountId = "travel"), navigator.current)
    }

    @Test
    fun everySlideHasItsOwnNewestTransactions() {
        repository.transactions.value = listOf(
            transaction("card", uah(-99_00), LocalDateTime(2026, 12, 20, 9, 5)),
            transaction("income", uah(10_00), LocalDateTime(2026, 12, 19, 9, 0)),
            transaction("a", uah(1_00), LocalDateTime(2026, 12, 4, 9, 0)),
            transaction("b", uah(1_00), LocalDateTime(2026, 12, 3, 9, 0)),
            transaction("fifth", uah(1_00), LocalDateTime(2026, 12, 2, 9, 0)),
            transaction("euro", eur(5_00), LocalDateTime(2026, 12, 19, 18, 0), accountId = TRAVEL.id),
        )

        val state = viewModel().state.value

        assertEquals(listOf("card", "income", "a", "b"), state.recentIds("account-everyday"))
        assertEquals(listOf("euro"), state.recentIds("account-travel"))
        assertEquals(emptyList(), state.recentIds("account-savings"))
        assertEquals(listOf("card"), state.recentIds("card-visa"))
        val days = state.accounts.first().recent.orEmpty().map { it.day }
        assertTrue(days[0].isToday && days[1].isYesterday)
    }

    @Test
    fun recentFollowsTheHistory() = runTest {
        val viewModel = viewModel()
        assertEquals(emptyList(), viewModel.state.value.recentIds("account-everyday"))

        repository.transactions.value = listOf(transaction("new", uah(-1_00), LocalDateTime(2026, 12, 20, 9, 5)))
        repository.historyChanges.emit(Unit)

        assertEquals(listOf("new"), viewModel.state.value.recentIds("account-everyday"))
        assertEquals(listOf("new"), viewModel.state.value.recentIds("card-visa"))
    }

    @Test
    fun aRecentLineOpensItsPaymentOrTheWholeHistoryOfItsSlide() {
        val at = LocalDateTime(2026, 12, 20, 9, 5)
        repository.transactions.value = listOf(
            transaction("paid", uah(-1_00), at, TransactionKind.PaymentOut).copy(paymentId = "p1"),
            transaction("card", uah(-1_00), at),
        )
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.RecentClicked("account-everyday", "gone"))
        assertEquals(BankingRoute.Overview, navigator.current)
        viewModel.onIntent(OverviewIntent.RecentClicked("account-everyday", "paid"))
        assertEquals(TransfersRoute.PaymentDetails("p1"), navigator.current)
        viewModel.onIntent(OverviewIntent.RecentClicked("account-everyday", "card"))
        assertEquals(AccountsRoute.AccountHistory("everyday"), navigator.current)
        viewModel.onIntent(OverviewIntent.RecentClicked("card-visa", "card"))
        assertEquals(AccountsRoute.AccountHistory("everyday", cardId = "visa"), navigator.current)
    }

    @Test
    fun allOpensTheWholeHistoryOfTheSlide() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.AllRecentClicked("account-travel"))
        assertEquals(AccountsRoute.AccountHistory("travel"), navigator.current)
        viewModel.onIntent(OverviewIntent.AllRecentClicked("card-visa"))
        assertEquals(AccountsRoute.AccountHistory("everyday", cardId = "visa"), navigator.current)
    }

    @Test
    fun isEmptyOnlyWithoutAccounts() {
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.isEmpty)

        repository.cards.value = emptyList()
        repository.accounts.value = emptyList()

        assertTrue(viewModel.state.value.isEmpty)
        assertFalse(OverviewUiState().isEmpty, "still loading")
    }

    @Test
    fun anAccountCanBeOpenedInEveryCurrencyOnce() {
        val viewModel = viewModel()
        repository.accounts.value = emptyList()
        assertTrue(OverviewSlide.OpenAccount in viewModel.state.value.slides)

        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(AccountsRoute.OpenAccount, navigator.current)
        navigator.back()

        repository.accounts.value = listOf(EVERYDAY, TRAVEL, DOLLARS)
        assertFalse(OverviewSlide.OpenAccount in viewModel.state.value.slides)
        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun theIdentityCheckComesBeforeAnAccount() {
        repository.accounts.value = emptyList()
        identity.value = IdentityStatus.Unconfirmed
        val viewModel = viewModel()
        assertEquals(IdentityStatus.Unconfirmed, viewModel.state.value.identity)

        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(1 to BankingRoute.Overview, checksOpened to navigator.current)

        identity.value = IdentityStatus.Confirmed
        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(1 to AccountsRoute.OpenAccount, checksOpened to navigator.current)
    }

    @Test
    fun accountsShowBeforeTheIdentityIsKnown() {
        val state = viewModel(status = emptyFlow()).state.value

        assertEquals(3 to null, state.accounts.size to state.identity)
    }

    @Test
    fun anUnknownSlideOpensNothing() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.SlideClicked("missing"))

        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun miniAppsAreOrderedAndOpenOnTop() {
        val rates = FakeMiniApp("rates", order = 20)
        val viewModel = viewModel(miniApps = listOf(rates, FakeMiniApp("split", order = 10)))
        assertEquals(listOf(MiniAppItem("split"), MiniAppItem("rates")), viewModel.state.value.miniApps)

        viewModel.onIntent(OverviewIntent.MiniAppClicked("gone"))
        viewModel.onIntent(OverviewIntent.MiniAppClicked("rates"))

        assertEquals(listOf(BankingRoute.Overview, rates.entryRoute), navigator.backStack.value)
    }

    @Test
    fun aBadgeFollowsItsCountAndSurvivesAChangeInTheBank() {
        val count = MutableStateFlow(2)
        val viewModel = viewModel(
            miniApps = listOf(FakeMiniApp("split", order = 10), FakeMiniApp("subscriptions", order = 20)),
            badges = listOf(FakeBadge("subscriptions", count)),
        )

        repository.accounts.value = emptyList()
        assertEquals(
            listOf(MiniAppItem("split"), MiniAppItem("subscriptions", badge = 2)),
            viewModel.state.value.miniApps,
        )

        count.value = 0
        assertEquals(listOf(MiniAppItem("split"), MiniAppItem("subscriptions")), viewModel.state.value.miniApps)
    }

    @Test
    fun aBrokenBadgeLeavesTheMiniAppWithoutOne() {
        val broken = flow<Int> { error("boom") }

        val viewModel = viewModel(badges = listOf(FakeBadge("split", broken)))

        assertEquals(listOf(MiniAppItem("split")), viewModel.state.value.miniApps)
    }

    @Test
    fun twoMiniAppsWithOneIdFailFast() {
        assertFailsWith<IllegalArgumentException> {
            viewModel(miniApps = listOf(FakeMiniApp("split", order = 10), FakeMiniApp("split", order = 20)))
        }
    }

    @Test
    fun theGreetingOpensMyAccount() {
        viewModel().onIntent(OverviewIntent.ProfileClicked)

        assertEquals(1, profileOpened)
    }

    private class FakeMiniApp(override val id: String, override val order: Int) : MiniApp {
        override val entryRoute: Route = FakeRoute(id)
    }

    private class FakeBadge(override val id: String, override val count: Flow<Int>) : MiniAppBadge

    private data class FakeRoute(val id: String) : Route
}

private val OverviewUiState.accounts get() = slides.filterIsInstance<OverviewSlide.Account>()
private val OverviewUiState.cards get() = slides.filterIsInstance<OverviewSlide.Card>()

private fun OverviewUiState.recentIds(key: String) =
    slides.first { it.key == key }.recent?.map { it.transaction.id }

private val DOLLARS = SAVINGS.copy(id = AccountId("dollars"), balance = Money(0, Currency.USD))

/** Two payments of 100, on 20 November and 20 December. */
private fun loan(id: String, status: LoanStatus, vararg payments: LoanPaymentStatus) = Loan(
    id = LoanId(id),
    amount = uah(200_00),
    months = 2,
    rateBasisPoints = 2_400,
    startedOn = LocalDate(2026, 10, 20),
    status = status,
    owed = uah(190_00),
    payoff = uah(191_00),
    payments = payments.mapIndexed { index, payment ->
        LoanPayment(index + 1, LocalDate(2026, 11 + index, 20), uah(100_00), payment)
    },
)
