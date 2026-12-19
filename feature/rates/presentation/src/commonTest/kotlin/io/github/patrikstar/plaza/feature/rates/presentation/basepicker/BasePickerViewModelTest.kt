package io.github.patrikstar.plaza.feature.rates.presentation.basepicker

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesRoute
import io.github.patrikstar.plaza.feature.rates.presentation.testing.FakeAppSettingsSource
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class BasePickerViewModelTest {

    private val settingsSource = FakeAppSettingsSource()
    private val selectedBase = SelectedBaseCurrency(settingsSource)
    private val navigator = Navigator(RatesRoute.Rates).apply { navigate(RatesRoute.PickBase) }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsOnTheCurrentBase() {
        val state = BasePickerViewModel(selectedBase, navigator).state.value

        assertEquals("EUR", state.selectedCode)
        assertEquals(listOf("EUR", "USD", "UAH"), state.codes.take(3))
    }

    @Test
    fun startsOnTheDefaultCurrencyFromSettings() {
        settingsSource.settings.value = AppSettings(defaultCurrency = Currency.UAH)

        assertEquals("UAH", BasePickerViewModel(selectedBase, navigator).state.value.selectedCode)
    }

    @Test
    fun pickWinsOverTheDefaultCurrency() = runTest {
        selectedBase.select(Currency.USD)

        settingsSource.settings.value = AppSettings(defaultCurrency = Currency.UAH)

        assertEquals(Currency.USD, selectedBase.base.first())
    }

    @Test
    fun doneSelectsAndCloses() = runTest {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("UAH"))
        viewModel.onIntent(BasePickerIntent.DoneClicked)

        assertEquals(Currency.UAH, selectedBase.base.first())
        assertEquals(listOf(RatesRoute.Rates), navigator.backStack.value)
    }

    @Test
    fun closeKeepsTheBase() = runTest {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("UAH"))
        viewModel.onIntent(BasePickerIntent.CloseClicked)

        assertEquals(Currency.EUR, selectedBase.base.first())
        assertEquals(listOf(RatesRoute.Rates), navigator.backStack.value)
    }

    @Test
    fun unknownCodeIsIgnored() {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("XXX"))

        assertEquals("EUR", viewModel.state.value.selectedCode)
    }
}
