package io.github.patrikstar.plaza.feature.banking.presentation.open

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenAccountViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository().apply { accounts.value = listOf(EVERYDAY) }
    private val navigator = Navigator(Home).apply {
        navigate(BankingRoute.Overview)
        navigate(BankingRoute.OpenAccount)
    }

    // Not before the main dispatcher is replaced: it loads at once.
    private val viewModel by lazy { OpenAccountViewModel(repository, navigator) }
    private val state get() = viewModel.state.value

    @Test
    fun opensTheAccountOnceAndCloses() {
        viewModel.onIntent(OpenAccountIntent.NameChanged("  Travel "))
        viewModel.onIntent(OpenAccountIntent.CurrencySelected("USD"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)
        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        val opened = repository.opened.single()
        assertEquals("Travel", opened.name)
        assertEquals(Currency.USD, opened.currency)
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
    fun offersOnlyCurrenciesWithoutAnAccount() {
        assertEquals(listOf("EUR", "USD") to "EUR", state.currencies to state.currencyCode)

        viewModel.onIntent(OpenAccountIntent.CurrencySelected("UAH"))
        assertEquals("EUR", state.currencyCode)

        repository.accounts.value = listOf(EVERYDAY, TRAVEL)
        assertEquals(listOf("USD") to "USD", state.currencies to state.currencyCode)
    }

    @Test
    fun aTakenCurrencyIsSaidInTheForm() {
        repository.openOutcomes += Outcome.Failure(AppError(BankingErrorCodes.CURRENCY_TAKEN))
        viewModel.onIntent(OpenAccountIntent.NameChanged("Travel"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        assertTrue(state.isCurrencyTaken)
        assertFalse(state.canOpen)

        viewModel.onIntent(OpenAccountIntent.CurrencySelected("USD"))
        assertTrue(state.canOpen)
    }
}
