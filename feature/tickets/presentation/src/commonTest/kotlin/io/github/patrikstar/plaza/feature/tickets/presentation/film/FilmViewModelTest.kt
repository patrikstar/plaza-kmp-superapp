package io.github.patrikstar.plaza.feature.tickets.presentation.film

import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.moment
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.showing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class FilmViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository()
    private val navigator = Navigator(Home)

    private fun viewModel(filmId: String = "orbit") =
        FilmViewModel(TicketsRoute.Film(filmId), repository, FakeMoneyFormatter, Now { moment }, navigator)

    @Test
    fun theWeekBeginsTodayWhereTheCinemaIs() = runTest {
        repository.showings = listOf(showing("a", 10.hours, 0, 6), showing("b", 14.hours, 0, 0))
        val viewModel = viewModel()
        runCurrent()

        val state = viewModel.state.value
        assertEquals("Quiet Orbit", state.film?.title)
        assertEquals(7, state.days.size)
        // It is after midnight in Kyiv, and still yesterday by UTC.
        assertEquals(DateUi(2027, 1, 2), state.days.first().date)
        assertEquals(listOf(LocalDate(2027, 1, 2)), repository.searches)

        val (first, soldOut) = state.showings
        assertEquals(6, first.free)
        assertEquals("1", first.hall)
        assertEquals(10 to 30, first.startsAt.hour to first.startsAt.minute)
        assertEquals(12 to 34, first.endsAt?.hour to first.endsAt?.minute)
        assertEquals(true, first.price?.contains("300"), "The cheap seats are gone")
        assertNull(soldOut.price)

        viewModel.onIntent(FilmIntent.ShowingClicked("a"))
        assertEquals(TicketsRoute.Seats("a"), navigator.backStack.value.last())
    }

    @Test
    fun anotherDayHasItsOwnShowings() = runTest {
        repository.showings = listOf(showing("a", 10.hours, 1, 1))
        val viewModel = viewModel()
        runCurrent()
        repository.showings = emptyList()
        viewModel.onIntent(FilmIntent.DaySelected(viewModel.state.value.days[2].epochDay))
        runCurrent()

        assertEquals(LocalDate(2027, 1, 4), repository.searches.last())
        assertEquals(emptyList(), viewModel.state.value.showings)
        assertFalse(viewModel.state.value.isLoading)

        repository.showings = listOf(showing("c", 60.hours, 1, 1))
        viewModel.onRefresh()
        runCurrent()
        assertEquals(listOf("c"), viewModel.state.value.showings.map { it.eventId })
    }

    @Test
    fun aFilmThatIsGoneIsNotFound() = runTest {
        val viewModel = viewModel("unknown")
        runCurrent()
        assertNull(viewModel.state.value.film)
        assertNotNull(viewModel.overlays.value.dialog)
    }
}
