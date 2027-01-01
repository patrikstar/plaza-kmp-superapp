package io.github.patrikstar.plaza.feature.tickets.presentation.search

import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.moment
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository()
    private val navigator = Navigator(Home)

    private fun viewModel(now: Now = Now { moment }) = SearchViewModel(repository, now, navigator)

    @Test
    fun todayIsTheOneOfTheCityTheTrainLeaves() = runTest {
        val viewModel = viewModel()
        runCurrent()

        viewModel.onIntent(SearchIntent.FromSelected("KYI"))
        assertEquals(DateUi(2027, 1, 2), viewModel.state.value.days.first().date)
        viewModel.onIntent(SearchIntent.FromSelected("REY"))

        assertEquals(DateUi(2027, 1, 1), viewModel.state.value.days.first().date)
        assertEquals(31, viewModel.state.value.days.size)
    }

    @Test
    fun choosingTheOtherCitySwapsThem() = runTest {
        val viewModel = viewModel()
        runCurrent()
        fun cities() = viewModel.state.value.let { it.from?.id to it.to?.id }

        viewModel.onIntent(SearchIntent.FromSelected("KYI"))
        assertFalse(viewModel.state.value.canSearch)
        viewModel.onIntent(SearchIntent.ToSelected("WAW"))
        assertTrue(viewModel.state.value.canSearch)
        viewModel.onIntent(SearchIntent.ToSelected("KYI"))
        assertEquals<Pair<String?, String?>>("WAW" to "KYI", cities())
        viewModel.onIntent(SearchIntent.FromSelected("KYI"))
        assertEquals<Pair<String?, String?>>("KYI" to "WAW", cities())
        viewModel.onIntent(SearchIntent.SwapClicked)
        assertEquals<Pair<String?, String?>>("WAW" to "KYI", cities())
    }

    @Test
    fun theSearchHasTheChosenDay() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.onIntent(SearchIntent.FromSelected("KYI"))
        viewModel.onIntent(SearchIntent.ToSelected("WAW"))
        viewModel.onIntent(SearchIntent.DaySelected(viewModel.state.value.days[3].epochDay))
        viewModel.onIntent(SearchIntent.SearchClicked)

        assertEquals(listOf(Home, TicketsRoute.Trains("KYI", "WAW", "2027-01-05")), navigator.backStack.value)
    }

    @Test
    fun seatsWaitForThePaymentUntilTheTimeIsOver() = runTest {
        repository.hold.value = order("held", OrderStatus.Held)
        val viewModel = viewModel(now = { moment + currentTime.milliseconds })
        runCurrent()
        assertEquals(600, viewModel.state.value.hold?.secondsLeft)

        advanceTimeBy(61.seconds)
        runCurrent()
        assertEquals(539, viewModel.state.value.hold?.secondsLeft)

        advanceTimeBy(10.minutes)
        runCurrent()
        assertNull(viewModel.state.value.hold)
    }

    @Test
    fun theNextTripIsTheFirstToCome() = runTest {
        repository.orders.value = listOf(
            order("later", startsIn = 50.hours),
            order("returned", OrderStatus.Refunded, startsIn = 1.hours),
            order("on the way", startsIn = (-5).hours),
            order("over", startsIn = (-50).hours),
        )
        val viewModel = viewModel()
        runCurrent()
        assertEquals("on the way", viewModel.state.value.next?.id)
    }
}
