package io.github.patrikstar.plaza.feature.accounts.presentation.history

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.AmountRange
import io.github.patrikstar.plaza.feature.accounts.api.DayRange
import io.github.patrikstar.plaza.feature.accounts.api.TransactionFilter
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.accounts.api.TransactionStatus
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeOpenTransfers
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.PIGGY_BANK
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.VISA
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.transaction
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class AccountHistoryViewModelTest : MainDispatcherTest() {

    private val repository = FakeAccountsRepository()
    private val openTransfers = FakeOpenTransfers()
    private var paymentsInSplit: Flow<Map<String, BankPaymentInSplit>> = flowOf(emptyMap())
    private val navigator = Navigator(Home).apply { navigate(AccountsRoute.AccountHistory(EVERYDAY.id.value)) }

    private fun viewModel(
        cardId: String? = null,
        navigator: Navigator = this.navigator,
        accountId: AccountId = EVERYDAY.id,
    ) =
        AccountHistoryViewModel(
            AccountsRoute.AccountHistory(accountId.value, cardId),
            repository,
            FakeMoneyFormatter,
            { TODAY },
            navigator,
            openTransfers,
            { navigator.replaceAll(listOf(Home)) },
            { paymentsInSplit },
        )

    @Test
    fun showsTheAccountWithItsBalance() {
        val state = viewModel().state.value

        assertEquals("Everyday", state.accountName)
        assertEquals("UA90 3052 9929 9000 4149 1234 5678 9", state.iban)
        assertEquals("UAH 1000000", state.balance)
        assertTrue(state.canTransfer)
    }

    @Test
    fun anEmptyAccountIsClosedAfterAQuestion() {
        repository.accounts.value = listOf(EVERYDAY.copy(balance = uah(0)), TRAVEL)
        val navigator = Navigator(Home).apply {
            navigate(AccountsRoute.CardDetails(VISA.id.value))
            navigate(AccountsRoute.AccountHistory(EVERYDAY.id.value))
        }
        val viewModel = viewModel(navigator = navigator)

        viewModel.onIntent(AccountHistoryIntent.CloseClicked)

        assertEquals(AccountHistoryDialog.ConfirmClose("Everyday"), viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.closedAccounts.value)

        viewModel.onIntent(AccountHistoryIntent.CloseConfirmed)

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(listOf(EVERYDAY.id), repository.closedAccounts.value.map { it.id })
        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    @Test
    fun savingsShowWhatTheyEarnAndCloseWithTheirMoney() {
        repository.accounts.value = listOf(EVERYDAY)
        repository.savings.value = listOf(PIGGY_BANK)
        val viewModel = viewModel(accountId = PIGGY_BANK.account.id)

        val state = viewModel.state.value
        assertEquals("Piggy bank" to "", state.accountName to state.iban)
        assertEquals(
            SavingsUi("10%", "UAH 1041", HistoryItem.DayHeader(2027, 1, 1, isToday = false, isYesterday = false)),
            state.savings,
        )
        assertTrue(state.canTransfer && state.canClose)

        viewModel.onIntent(AccountHistoryIntent.CloseClicked)
        assertEquals(
            AccountHistoryDialog.ConfirmCloseSavings("Piggy bank", "Everyday"),
            viewModel.overlays.value.dialog,
        )
        viewModel.onIntent(AccountHistoryIntent.CloseConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.savings.value)
    }

    @Test
    fun savingsKeepTheirCurrentAccountOpen() {
        repository.accounts.value = listOf(EVERYDAY.copy(balance = uah(0)))
        repository.savings.value = listOf(PIGGY_BANK)
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.canTransfer)
        assertNull(viewModel.state.value.savings)

        viewModel.onIntent(AccountHistoryIntent.CloseClicked)

        assertEquals(AccountHistoryDialog.SavingsOpen, viewModel.overlays.value.dialog)
    }

    @Test
    fun saysWhatKeepsAnAccountFromClosing() {
        val withMoney = viewModel()
        withMoney.onIntent(AccountHistoryIntent.CloseClicked)
        assertEquals(AccountHistoryDialog.NotEmpty, withMoney.overlays.value.dialog)

        repository.accounts.value = listOf(EVERYDAY.copy(balance = uah(0)))
        for ((code, dialog) in listOf(
            AccountsErrorCodes.PAYMENT_PENDING to AccountHistoryDialog.PaymentPending,
            AccountsErrorCodes.NOT_EMPTY to AccountHistoryDialog.NotEmpty,
            AccountsErrorCodes.LOAN_OPEN to AccountHistoryDialog.LoanOpen,
            AccountsErrorCodes.SAVINGS_OPEN to AccountHistoryDialog.SavingsOpen,
        )) {
            repository.closeOutcomes += Outcome.Failure(AppError(code))
            val viewModel = viewModel()
            viewModel.onIntent(AccountHistoryIntent.CloseClicked)
            viewModel.onIntent(AccountHistoryIntent.CloseConfirmed)
            assertEquals(dialog, viewModel.overlays.value.dialog)
        }
        assertEquals(AccountsRoute.AccountHistory(EVERYDAY.id.value), navigator.current)
    }

    @Test
    fun aClosedAccountOnlyShowsItsHistory() {
        repository.accounts.value = listOf(TRAVEL, SAVINGS)
        repository.closedAccounts.value = listOf(EVERYDAY.copy(balance = uah(0), closedOn = TODAY))

        val state = viewModel().state.value

        assertEquals("Everyday", state.accountName)
        assertTrue(state.closedOn!!.isToday)
        assertFalse(state.canTransfer || state.canClose)
    }

    @Test
    fun putsADayHeaderBeforeEachDay() = runTest {
        repository.transactions.value = listOf(
            transaction("3", uah(-245_00), LocalDateTime(2026, 12, 20, 14, 5)),
            transaction("2", uah(62_000_00), LocalDateTime(2026, 12, 19, 10, 0)),
            transaction("1", uah(-90_00), LocalDateTime(2026, 12, 19, 9, 30)),
            transaction("0", uah(-12_00), LocalDateTime(2026, 12, 1, 9, 0)),
        )

        val items = viewModel().history.asSnapshot()

        assertEquals(
            listOf("day-2026-12-20", "3", "day-2026-12-19", "2", "1", "day-2026-12-1", "0"),
            items.map { it.key },
        )
        val today = items[0] as HistoryItem.DayHeader
        val yesterday = items[2] as HistoryItem.DayHeader
        assertTrue(today.isToday && yesterday.isYesterday)
        val payment = items[1] as HistoryItem.Transaction
        assertEquals("\u2212UAH 24500", payment.amount)
        assertEquals(TransactionKindUi.CardPayment, payment.kind)
        assertEquals("1111", payment.cardLast4)
        assertEquals(14 to 5, payment.hour to payment.minute)
        assertEquals("+UAH 6200000", (items[3] as HistoryItem.Transaction).amount)
    }

    @Test
    fun marksWhatIsInSplit() = runTest {
        val at = LocalDateTime(2026, 12, 20, 14, 5)
        val payment = transaction("4", uah(-10_00), at, TransactionKind.PaymentOut)
            .copy(paymentId = "p1", status = TransactionStatus.Completed)
        repository.transactions.value = listOf(
            payment,
            payment.copy(id = TransactionId("3"), paymentId = "debt"),
            transaction("2", uah(-10_00), at),
            transaction("1", uah(-10_00), at),
        )
        val inSplit = MutableStateFlow<Map<String, BankPaymentInSplit>>(mapOf("debt" to BankPaymentInSplit.SettledDebt))
        paymentsInSplit = inSplit
        val viewModel = viewModel()
        assertEquals(emptyList(), viewModel.idsInSplit())

        inSplit.value += mapOf("p1" to EXPENSE, "2" to EXPENSE)

        assertEquals(listOf("4", "2"), viewModel.idsInSplit())
    }

    @Test
    fun aSplitThatCantBeReadLeavesTheHistoryAsItIs() = runTest {
        repository.transactions.value = listOf(transaction("1", uah(-10_00), LocalDateTime(2026, 12, 20, 14, 5)))
        paymentsInSplit = flow { error("database") }

        assertEquals(listOf("1"), viewModel().transactionIds())
    }

    @Test
    fun aCardPaymentOpensItsSheet() {
        viewModel().onIntent(AccountHistoryIntent.CardPaymentClicked("1"))

        assertEquals(AccountsRoute.CardPayment("1"), navigator.current)
    }

    @Test
    fun loadsPagesAsTheListScrolls() = runTest {
        repository.transactions.value = (200 downTo 1).map { index ->
            transaction("$index", uah(-index.toLong()), LocalDateTime(2026, 12, 20, 12, 0))
        }

        val items = viewModel().history.asSnapshot { scrollTo(index = 150) }

        assertTrue(items.count { it is HistoryItem.Transaction } >= 150)
        assertTrue(repository.pageRequests > 1)
    }

    @Test
    fun aHistoryThatCantBeFollowedIsUpToDateAfterRetry() = runTest {
        val old = transaction("1", uah(-90_00), LocalDateTime(2026, 12, 20, 9, 0))
        repository.transactions.value = listOf(old)
        repository.historyFailure = IllegalStateException("database")
        val viewModel = viewModel()
        val dialog = assertIs<ScreenDialog.LoadFailed>(viewModel.overlays.value.dialog)
        assertEquals(listOf("1"), viewModel.transactionIds())

        // Nobody was told about this one.
        repository.transactions.value =
            listOf(transaction("2", uah(500_00), LocalDateTime(2026, 12, 20, 10, 0)), old)
        repository.historyFailure = null
        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(listOf("2", "1"), viewModel.transactionIds())
    }

    @Test
    fun aFilterShowsOneSideOfTheLedger() = runTest {
        repository.transactions.value = listOf(
            transaction("2", uah(500_00), LocalDateTime(2026, 12, 20, 10, 0), TransactionKind.TransferIn),
            transaction("1", uah(-90_00), LocalDateTime(2026, 12, 20, 9, 0)),
        )
        val viewModel = viewModel()

        viewModel.onIntent(AccountHistoryIntent.FilterSelected(HistoryFilter.MoneyIn))

        assertEquals(HistoryFilter.MoneyIn, viewModel.state.value.filter)
        val transactions = viewModel.history.asSnapshot().filterIsInstance<HistoryItem.Transaction>()
        assertEquals(listOf("2"), transactions.map { it.id })
        assertEquals(TransactionKindUi.TransferIn, transactions.single().kind)
    }

    @Test
    fun aCardShowsOnlyWhatItPaidAlsoAfterASearch() = runTest {
        repository.transactions.value = listOf(
            transaction("2", uah(500_00), LocalDateTime(2026, 12, 20, 10, 0)),
            transaction("1", uah(-90_00), LocalDateTime(2026, 12, 20, 9, 0)),
        )
        repository.cards.value = listOf(VISA.copy(name = "Online"))
        val viewModel = viewModel(cardId = VISA.id.value)

        assertEquals("1111", viewModel.state.value.cardLast4)
        assertEquals("Online", viewModel.state.value.cardName)
        assertFalse(viewModel.state.value.canTransfer)
        assertEquals(listOf("1"), viewModel.transactionIds())

        viewModel.onIntent(AccountHistoryIntent.SearchClicked)
        viewModel.onIntent(AccountHistoryIntent.PeriodSelected(fromEpochDay = 20_000, toEpochDay = 21_000))
        viewModel.onIntent(AccountHistoryIntent.BackClicked)
        assertEquals(listOf("1"), viewModel.transactionIds())
        assertTrue(repository.queries.all { it.cardId == VISA.id })
    }

    @Test
    fun transfersFromThisAccount() {
        viewModel().onIntent(AccountHistoryIntent.TransferClicked)

        assertEquals(listOf(EVERYDAY.id.value), openTransfers.transfersFrom)
    }

    @Test
    fun typedTextIsSearchedOnceTheUserPauses() = runTest {
        repository.transactions.value = listOf(
            transaction("12", uah(-90_00), LocalDateTime(2026, 12, 20, 10, 0)),
            transaction("3", uah(-90_00), LocalDateTime(2026, 12, 20, 9, 0)),
        )
        val viewModel = searching()

        viewModel.onIntent(AccountHistoryIntent.SearchTextChanged("Title 1"))
        advanceTimeBy(200)
        viewModel.onIntent(AccountHistoryIntent.SearchTextChanged("Title 12 "))
        advanceTimeBy(AccountHistoryViewModel.SEARCH_DELAY)
        runCurrent()

        assertEquals("Title 12 ", viewModel.state.value.searchText)
        assertEquals(listOf("12"), viewModel.transactionIds())
        assertEquals(setOf("Title 12"), repository.queries.map { it.text }.toSet())
    }

    @Test
    fun aPeriodCoversTheDaysPicked() = runTest {
        val from = LocalDate(2026, 12, 1)
        val to = LocalDate(2026, 12, 5)
        val viewModel = searching()

        viewModel.onIntent(AccountHistoryIntent.PeriodSelected(from.toEpochDays(), to.toEpochDays()))

        assertEquals(DayUi(to.toEpochDays(), 2026, 12, 5), viewModel.state.value.period?.to)
        assertEquals(TransactionQuery(period = DayRange(from, to)), viewModel.lastQuery())

        viewModel.onIntent(AccountHistoryIntent.PeriodCleared)

        assertNull(viewModel.state.value.period)
        assertEquals(TransactionQuery(), viewModel.lastQuery())
    }

    @Test
    fun anAmountRangeMayHaveOneOpenEnd() = runTest {
        val viewModel = searching()

        viewModel.onIntent(AccountHistoryIntent.AmountClicked)
        viewModel.onIntent(AccountHistoryIntent.AmountFromChanged("500"))
        viewModel.onIntent(AccountHistoryIntent.AmountApplied)

        assertNull(viewModel.state.value.amountForm)
        assertEquals(AmountRangeUi(from = "UAH 50000", to = null), viewModel.state.value.amountRange)
        assertEquals(TransactionQuery(amount = AmountRange(uah(500_00), null)), viewModel.lastQuery())
    }

    @Test
    fun theAmountFormOpensWithTheRangeInUseAndEmptyingItClearsTheRange() = runTest {
        val viewModel = searching()
        viewModel.onIntent(AccountHistoryIntent.AmountClicked)
        viewModel.onIntent(AccountHistoryIntent.AmountFromChanged("200"))
        viewModel.onIntent(AccountHistoryIntent.AmountToChanged("300,50"))
        viewModel.onIntent(AccountHistoryIntent.AmountApplied)

        viewModel.onIntent(AccountHistoryIntent.AmountClicked)
        val form = viewModel.state.value.amountForm!!
        assertEquals(listOf("200", "300.50", "UAH"), listOf(form.from, form.to, form.currencyCode))
        viewModel.onIntent(AccountHistoryIntent.AmountFromChanged(""))
        viewModel.onIntent(AccountHistoryIntent.AmountToChanged(" "))
        viewModel.onIntent(AccountHistoryIntent.AmountApplied)

        assertNull(viewModel.state.value.amountRange)
        assertEquals(TransactionQuery(), viewModel.lastQuery())
    }

    @Test
    fun aWrongAmountRangeIsNotApplied() = runTest {
        val viewModel = searching()
        viewModel.onIntent(AccountHistoryIntent.AmountClicked)

        viewModel.onIntent(AccountHistoryIntent.AmountFromChanged("300"))
        viewModel.onIntent(AccountHistoryIntent.AmountToChanged("200"))
        assertTrue(viewModel.state.value.amountForm!!.isReversed)
        viewModel.onIntent(AccountHistoryIntent.AmountApplied)
        assertNull(viewModel.state.value.amountRange)

        viewModel.onIntent(AccountHistoryIntent.AmountToChanged("abc"))
        val form = viewModel.state.value.amountForm!!
        assertEquals(AmountInputError.InvalidFormat, form.toError)
        assertFalse(form.isReversed || form.canApply)
        assertEquals(TransactionQuery(), viewModel.lastQuery())
    }

    @Test
    fun backClosesTheSearchFirstAndKeepsTheFilter() = runTest {
        val viewModel = searching()
        viewModel.onIntent(AccountHistoryIntent.FilterSelected(HistoryFilter.MoneyOut))
        viewModel.onIntent(AccountHistoryIntent.PeriodSelected(20_000, 20_001))
        viewModel.onIntent(AccountHistoryIntent.SearchTextChanged("Title"))

        viewModel.onIntent(AccountHistoryIntent.BackClicked)
        advanceTimeBy(AccountHistoryViewModel.SEARCH_DELAY * 2)

        val state = viewModel.state.value
        assertEquals(AccountsRoute.AccountHistory(EVERYDAY.id.value), navigator.current)
        assertFalse(state.isSearching)
        assertEquals("", state.searchText)
        assertNull(state.period)
        assertEquals(HistoryFilter.MoneyOut, state.filter)
        assertEquals(TransactionQuery(filter = TransactionFilter.MoneyOut), viewModel.lastQuery())

        viewModel.onIntent(AccountHistoryIntent.BackClicked)
        assertEquals(Home, navigator.current)
    }

    private fun searching() = viewModel().apply { onIntent(AccountHistoryIntent.SearchClicked) }

    private suspend fun AccountHistoryViewModel.transactionIds(): List<String> =
        history.asSnapshot().filterIsInstance<HistoryItem.Transaction>().map { it.id }

    private suspend fun AccountHistoryViewModel.idsInSplit(): List<String> =
        history.asSnapshot().filterIsInstance<HistoryItem.Transaction>().filter { it.isInSplit }.map { it.id }

    /** What the list is loaded with now. */
    private suspend fun AccountHistoryViewModel.lastQuery(): TransactionQuery {
        history.asSnapshot()
        return repository.queries.last()
    }

    private companion object {
        val EXPENSE = BankPaymentInSplit.Expense("lviv", "Weekend in Lviv", "e1")
    }
}
