package io.github.patrikstar.plaza.feature.accounts.presentation.open

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.PIGGY_BANK
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenAccountViewModelTest : MainDispatcherTest() {

    private val repository = FakeAccountsRepository().apply { accounts.value = listOf(EVERYDAY) }
    private val navigator = Navigator(Home).apply {
        navigate(AccountsRoute.OpenAccount)
    }

    private var kind = AccountKind.Current

    // Not before the main dispatcher is replaced: it loads at once.
    private val viewModel by lazy { OpenAccountViewModel(kind, repository, navigator) }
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
        assertEquals(Home, navigator.current)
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
        assertEquals(AccountsRoute.OpenAccount, navigator.current)
        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        assertEquals(2, repository.opened.size)
        assertEquals(1, repository.opened.distinct().size)
        assertEquals(Home, navigator.current)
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
    fun savingsNeedACurrentAccountAndShowTheirRate() {
        kind = AccountKind.Savings
        repository.accounts.value = listOf(EVERYDAY, TRAVEL)

        assertTrue(state.isSavings)
        assertEquals(listOf("UAH", "EUR"), state.currencies)
        assertEquals("10%", state.rate)
        viewModel.onIntent(OpenAccountIntent.CurrencySelected("EUR"))
        assertEquals("2.5%", state.rate)

        viewModel.onIntent(OpenAccountIntent.NameChanged("Piggy bank"))
        viewModel.onIntent(OpenAccountIntent.OpenClicked)
        val opened = repository.opened.single()
        assertEquals(AccountKind.Savings to Currency.EUR, opened.kind to opened.currency)

        repository.accounts.value = listOf(EVERYDAY)
        repository.savings.value = listOf(PIGGY_BANK)
        val second = OpenAccountViewModel(kind, repository, navigator)
        assertEquals(emptyList(), second.state.value.currencies)
    }

    @Test
    fun withoutTheRatesThereIsNothingToOffer() {
        kind = AccountKind.Savings
        repository.ratesOutcome = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))

        assertEquals(emptyList(), state.currencies)
        val dialog = viewModel.overlays.value.dialog as ScreenDialog.LoadFailed

        repository.ratesOutcome = Outcome.Success(mapOf(Currency.UAH to 1000))
        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)
        assertEquals(listOf("UAH"), state.currencies)
    }

    @Test
    fun aTakenCurrencyIsSaidInTheForm() {
        repository.openOutcomes += Outcome.Failure(AppError(AccountsErrorCodes.CURRENCY_TAKEN))
        viewModel.onIntent(OpenAccountIntent.NameChanged("Travel"))

        viewModel.onIntent(OpenAccountIntent.OpenClicked)

        assertTrue(state.isCurrencyTaken)
        assertFalse(state.canOpen)

        viewModel.onIntent(OpenAccountIntent.CurrencySelected("USD"))
        assertTrue(state.canOpen)
    }
}
