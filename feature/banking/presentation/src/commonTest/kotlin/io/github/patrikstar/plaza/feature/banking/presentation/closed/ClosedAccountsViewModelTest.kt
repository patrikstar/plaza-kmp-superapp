package io.github.patrikstar.plaza.feature.banking.presentation.closed

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClosedAccountsViewModelTest : MainDispatcherTest() {

    @Test
    fun anAccountOpensItsHistory() {
        val repository = FakeBankingRepository().apply {
            closedAccounts.value = listOf(SAVINGS.copy(closedOn = TODAY))
        }
        val navigator = Navigator(BankingRoute.Overview).apply { navigate(BankingRoute.ClosedAccounts) }
        val viewModel = ClosedAccountsViewModel(repository, { TODAY }, navigator)

        val account = viewModel.state.value.accounts.single()
        assertEquals("Savings" to "UAH", account.name to account.currencyCode)
        assertTrue(account.closedOn.isToday)
        viewModel.onIntent(ClosedAccountsIntent.AccountClicked(account.id))

        assertEquals(BankingRoute.AccountHistory("savings"), navigator.current)
    }
}
