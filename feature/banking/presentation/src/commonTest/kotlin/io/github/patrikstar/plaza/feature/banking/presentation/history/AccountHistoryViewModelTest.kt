package io.github.patrikstar.plaza.feature.banking.presentation.history

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.transaction
import io.github.patrikstar.plaza.feature.banking.presentation.testing.uah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

class AccountHistoryViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository()
    private val navigator = Navigator(Home).apply { navigate(BankingRoute.AccountHistory(EVERYDAY.id.value)) }

    private fun viewModel() =
        AccountHistoryViewModel(EVERYDAY.id.value, repository, FakeMoneyFormatter, { TODAY }, navigator)

    @Test
    fun showsTheAccountWithItsBalance() {
        val state = viewModel().state.value

        assertEquals("Everyday", state.accountName)
        assertEquals("UA90 3052 9929 9000 4149 1234 5678 9", state.iban)
        assertEquals("UAH 1000000", state.balance)
        assertTrue(state.canTransfer)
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
    fun loadsPagesAsTheListScrolls() = runTest {
        repository.transactions.value = (200 downTo 1).map { index ->
            transaction("$index", uah(-index.toLong()), LocalDateTime(2026, 12, 20, 12, 0))
        }

        val items = viewModel().history.asSnapshot { scrollTo(index = 150) }

        assertTrue(items.count { it is HistoryItem.Transaction } >= 150)
        assertTrue(repository.pageRequests > 1)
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
    fun transfersFromThisAccount() {
        viewModel().onIntent(AccountHistoryIntent.TransferClicked)

        assertEquals(BankingRoute.Transfer(fromAccountId = EVERYDAY.id.value), navigator.current)
    }
}
