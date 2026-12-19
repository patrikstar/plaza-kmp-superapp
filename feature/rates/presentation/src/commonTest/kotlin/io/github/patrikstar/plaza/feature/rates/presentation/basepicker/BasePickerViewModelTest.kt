package io.github.patrikstar.plaza.feature.rates.presentation.basepicker

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class BasePickerViewModelTest {

    private val selectedBase = SelectedBaseCurrency()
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
    fun doneSelectsAndCloses() {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("UAH"))
        viewModel.onIntent(BasePickerIntent.DoneClicked)

        assertEquals(Currency.UAH, selectedBase.base.value)
        assertEquals(listOf(RatesRoute.Rates), navigator.backStack.value)
    }

    @Test
    fun closeKeepsTheBase() {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("UAH"))
        viewModel.onIntent(BasePickerIntent.CloseClicked)

        assertEquals(Currency.EUR, selectedBase.base.value)
        assertEquals(listOf(RatesRoute.Rates), navigator.backStack.value)
    }

    @Test
    fun unknownCodeIsIgnored() {
        val viewModel = BasePickerViewModel(selectedBase, navigator)

        viewModel.onIntent(BasePickerIntent.CurrencyClicked("XXX"))

        assertEquals("EUR", viewModel.state.value.selectedCode)
    }
}
