package io.github.patrikstar.plaza.feature.accounts.presentation.closed

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClosedAccountsViewModelTest : MainDispatcherTest() {

    @Test
    fun anAccountOpensItsHistory() {
        val repository = FakeAccountsRepository().apply {
            closedAccounts.value = listOf(SAVINGS.copy(closedOn = TODAY))
        }
        val navigator = Navigator(Home).apply { navigate(AccountsRoute.ClosedAccounts) }
        val viewModel = ClosedAccountsViewModel(repository, { TODAY }, navigator)

        val account = viewModel.state.value.accounts.single()
        assertEquals("Savings" to "UAH", account.name to account.currencyCode)
        assertTrue(account.closedOn.isToday)
        viewModel.onIntent(ClosedAccountsIntent.AccountClicked(account.id))

        assertEquals(AccountsRoute.AccountHistory("savings"), navigator.current)
    }
}
