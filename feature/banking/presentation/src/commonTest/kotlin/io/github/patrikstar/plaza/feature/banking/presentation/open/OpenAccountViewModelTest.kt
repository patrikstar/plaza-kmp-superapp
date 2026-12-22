package io.github.patrikstar.plaza.feature.banking.presentation.open

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenAccountViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository()
    private val navigator = Navigator(Home).apply {
        navigate(BankingRoute.Overview)
        navigate(BankingRoute.OpenAccount)
    }
    private val viewModel = OpenAccountViewModel(repository, navigator)
    private val state get() = viewModel.state.value

    @Test
    fun opensTheAccountOnceAndCloses() {
        viewModel.onIntent(OpenAccountIntent.NameChanged("  Travel "))
        viewModel.onIntent(OpenAccountIntent.CurrencySelected("EUR"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)
        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        val opened = repository.opened.single()
        assertEquals("Travel", opened.name)
        assertEquals(Currency.EUR, opened.currency)
        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun needsANameOfAtMostFortyCharacters() {
        assertFalse(state.canOpen)

        viewModel.onIntent(OpenAccountIntent.NameChanged("  "))
        assertFalse(state.canOpen)
        assertFalse(state.isNameTooLong)

        viewModel.onIntent(OpenAccountIntent.NameChanged("a".repeat(41)))
        assertFalse(state.canOpen)
        assertTrue(state.isNameTooLong)

        viewModel.onIntent(OpenAccountIntent.NameChanged("a".repeat(40)))
        assertTrue(state.canOpen)
        assertFalse(state.isNameTooLong)
    }

    @Test
    fun aRetryOpensTheSameAccount() {
        repository.openOutcomes += Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        viewModel.onIntent(OpenAccountIntent.NameChanged("Travel"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)
        assertEquals(BankingRoute.OpenAccount, navigator.current)
        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        assertEquals(2, repository.opened.size)
        assertEquals(1, repository.opened.distinct().size)
        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun theLimitIsSaidInTheForm() {
        repository.openOutcomes += Outcome.Failure(AppError(BankingErrorCodes.TOO_MANY_ACCOUNTS))
        viewModel.onIntent(OpenAccountIntent.NameChanged("Travel"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        assertTrue(state.isLimitReached)
        assertFalse(state.canOpen)
    }
}
