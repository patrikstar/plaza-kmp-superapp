package io.github.patrikstar.plaza.feature.rates.presentation.rates

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.RefreshError
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesRoute
import io.github.patrikstar.plaza.feature.rates.presentation.testing.FakeAppSettingsSource
import io.github.patrikstar.plaza.feature.rates.presentation.testing.FakeExchangeRatesRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class RatesViewModelTest : MainDispatcherTest() {

    private val repository = FakeExchangeRatesRepository()
    private val settingsSource = FakeAppSettingsSource()
    private val selectedBase = SelectedBaseCurrency(settingsSource)
    private val navigator = Navigator(Home).apply { navigate(RatesRoute.Rates) }

    private val eurRates = RatesSnapshot(
        base = Currency.EUR,
        rates = listOf(
            ExchangeRate.parse(Currency.EUR, Currency.USD, "1.071"),
            ExchangeRate.parse(Currency.EUR, Currency.UAH, "48.498"),
        ),
    )
    private val usdRates = RatesSnapshot(Currency.USD, listOf(ExchangeRate.parse(Currency.USD, Currency.EUR, "0.9337")))

    private fun createViewModel() = RatesViewModel(repository, selectedBase, FakeMoneyFormatter, navigator)

    @Test
    fun showsRatesWithTheDefaultAmountConverted() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)

        val state = createViewModel().state.value

        assertFalse(state.isLoading)
        assertEquals("EUR", state.baseCode)
        assertEquals(
            listOf(RateRow("USD", "1.071", "USD 10710"), RateRow("UAH", "48.498", "UAH 484980")),
            state.rows,
        )
    }

    @Test
    fun typingConvertsAgainWithoutLoading() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()

        viewModel.onIntent(RatesIntent.AmountChanged("2,50"))

        // 2.50 × 1.071 = 2.6775 → 2.68; 2.50 × 48.498 = 121.245 → 121.24 (half to even)
        assertEquals(listOf("USD 268", "UAH 12124"), viewModel.state.value.rows.map { it.converted })
        assertEquals(1, repository.calls.size)
    }

    @Test
    fun invalidAmountShowsTheErrorAndOnlyRates() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()

        viewModel.onIntent(RatesIntent.AmountChanged("12abc"))

        assertEquals(AmountInputError.InvalidFormat, viewModel.state.value.amountError)
        assertTrue(viewModel.state.value.rows.all { it.converted == null })
    }

    @Test
    fun emptyAmountIsNotAnError() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()

        viewModel.onIntent(RatesIntent.AmountChanged(""))

        assertNull(viewModel.state.value.amountError)
        assertTrue(viewModel.state.value.rows.all { it.converted == null })
    }

    @Test
    fun hugeAmountShowsNoResultInsteadOfCrashing() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()

        viewModel.onIntent(RatesIntent.AmountChanged("90000000000000000"))

        assertTrue(viewModel.state.value.rows.all { it.converted == null })
    }

    @Test
    fun newBaseLoadsItsRates() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        repository.results[Currency.USD] = Outcome.Success(usdRates)
        val viewModel = createViewModel()

        selectedBase.select(Currency.USD)

        assertEquals("USD", viewModel.state.value.baseCode)
        assertEquals(listOf(RateRow("EUR", "0.9337", "EUR 9337")), viewModel.state.value.rows)
    }

    @Test
    fun failedLoadIsABlockingDialogWithRetry() {
        repository.results[Currency.EUR] = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = createViewModel()

        val dialog = assertIs<ScreenDialog.LoadFailed>(viewModel.overlays.value.dialogs.single())
        assertEquals(ClientErrorCodes.NO_CONNECTION, dialog.code)

        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)

        assertEquals(2, viewModel.state.value.rows.size)
    }

    @Test
    fun refreshSkipsTheCacheAndSaysWhenItFailed() = runTest {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()
        repository.results[Currency.EUR] =
            Outcome.Success(eurRates.copy(refreshError = AppError(ClientErrorCodes.NO_CONNECTION)))

        viewModel.onRefresh()
        assertTrue(viewModel.overlays.value.isRefreshing)
        advanceUntilIdle()

        assertEquals(listOf(Currency.EUR to false, Currency.EUR to true), repository.calls)
        assertTrue(viewModel.state.value.isStale)
        assertEquals(2, viewModel.state.value.rows.size)
        assertEquals(
            ScreenOverlays(refreshError = RefreshError(ClientErrorCodes.NO_CONNECTION)),
            viewModel.overlays.value,
        )
    }

    @Test
    fun baseClickOpensThePickerAndBackLeaves() {
        repository.results[Currency.EUR] = Outcome.Success(eurRates)
        val viewModel = createViewModel()

        viewModel.onIntent(RatesIntent.BaseClicked)
        assertEquals(listOf(Home, RatesRoute.Rates, RatesRoute.PickBase), navigator.backStack.value)

        navigator.back()
        viewModel.onIntent(RatesIntent.BackClicked)
        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    /** Stands in for the shell's Home, which this feature doesn't know. */
    private data object Home : Route
}
