package io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeOpenSplit
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.transaction
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDateTime

class CardPaymentViewModelTest : MainDispatcherTest() {

    private val repository = FakeAccountsRepository().apply {
        val at = LocalDateTime(2026, 12, 20, 14, 5)
        transactions.value = listOf(transaction("1", uah(-90_00), at), transaction("2", uah(500_00), at))
    }
    private val inSplit = MutableStateFlow<Map<String, BankPaymentInSplit>>(emptyMap())
    private val openSplit = FakeOpenSplit()
    private val navigator = Navigator(Home)

    private fun open(id: String = "1"): CardPaymentViewModel {
        navigator.navigate(AccountsRoute.CardPayment(id))
        return CardPaymentViewModel(id, repository, { inSplit }, FakeMoneyFormatter, { TODAY }, navigator, openSplit)
    }

    @Test
    fun showsWhatWasPaid() {
        val state = open().state.value

        assertEquals(listOf("Title 1", "UAH 9000", "1111"), listOf(state.merchant, state.amount, state.cardLast4))
        assertEquals(true, state.day?.isToday)
        assertEquals(14 to 5, state.hour to state.minute)
        assertNull(state.splitGroupName)
    }

    @Test
    fun splittingLeavesTheSheetWithThePositiveAmount() {
        open().onIntent(CardPaymentIntent.SplitClicked)

        assertEquals(listOf(BankPayment("1", "Title 1", uah(90_00))), openSplit.shared)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aPaymentInSplitOpensItsGroup() {
        val viewModel = open()
        inSplit.value = mapOf("1" to BankPaymentInSplit.Expense("lviv", "Weekend in Lviv", "e1"))
        assertEquals("Weekend in Lviv", viewModel.state.value.splitGroupName)

        viewModel.onIntent(CardPaymentIntent.SplitClicked)

        assertEquals(listOf("lviv"), openSplit.groups)
        assertEquals(emptyList(), openSplit.shared)
    }

    @Test
    fun onlyACardPaymentIsShown() {
        assertEquals(ScreenDialog.NotFound, open("2").overlays.value.dialog)
        assertEquals(ScreenDialog.NotFound, open("gone").overlays.value.dialog)
    }
}
