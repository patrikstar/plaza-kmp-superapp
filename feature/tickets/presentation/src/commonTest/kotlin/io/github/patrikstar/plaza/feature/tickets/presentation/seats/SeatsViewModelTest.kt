package io.github.patrikstar.plaza.feature.tickets.presentation.seats

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SeatsViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository()
    private val navigator = Navigator(Home)

    private fun viewModel(eventId: String = "131") =
        SeatsViewModel(TicketsRoute.Seats(eventId), repository, FakeMoneyFormatter, navigator)

    private val SeatsViewModel.chosen get() = state.value.chosen.map { it.id }

    private fun SeatsViewModel.click(vararg seatIds: String) = seatIds.forEach { onIntent(SeatsIntent.SeatClicked(it)) }

    private fun SeatsViewModel.status(seatId: String) =
        assertNotNull(state.value.section).seats.single { it.id == seatId }.status

    @Test
    fun aFullCarriageIsNotTheFirstToShow() = runTest {
        repository.taken.value = List(5) { "1-${it + 1}" }.toSet() + "2-3"
        val viewModel = viewModel()
        runCurrent()

        val state = viewModel.state.value
        assertEquals(listOf(0, 4), state.sections.map { it.free })
        assertEquals("2", state.section?.id)
        assertEquals(SeatStatusUi.Taken, viewModel.status("2-3"))
        assertEquals(2, state.section?.classes?.size)
    }

    @Test
    fun seatsOfSeveralCarriagesAreOneOrder() = runTest {
        repository.taken.value = setOf("1-3")
        val viewModel = viewModel()
        runCurrent()
        assertNull(viewModel.state.value.total)

        viewModel.click("1-2", "1-3")
        viewModel.onIntent(SeatsIntent.SectionSelected("2"))
        viewModel.click("2-1", "2-4", "2-4")

        assertEquals(listOf("1-2", "2-1"), viewModel.chosen)
        assertNotNull(viewModel.state.value.total)
        viewModel.onIntent(SeatsIntent.ContinueClicked)
        runCurrent()
        val (id, seats) = repository.holds.single()
        assertEquals(setOf("1-2", "2-1"), seats)
        assertEquals(TicketsRoute.Checkout(id.value), navigator.backStack.value.last())
    }

    @Test
    fun noMoreThanFourSeats() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.effects.test {
            viewModel.click("1-1", "1-2", "1-3", "1-4", "1-5")
            assertEquals(SeatsEffect.TooManySeats(4), awaitItem())
        }
        assertEquals(4, viewModel.chosen.size)
    }

    @Test
    fun aSeatSomebodyTookIsNoLongerChosen() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.click("1-2", "1-3")
        viewModel.effects.test {
            repository.taken.value = setOf("1-3", "1-5")
            assertEquals(SeatsEffect.SeatsGone(listOf(ChosenSeat("1-3", "1", "3"))), awaitItem())
        }
        assertEquals(listOf("1-2"), viewModel.chosen)
        assertEquals(SeatStatusUi.Taken, viewModel.status("1-3"))
    }

    @Test
    fun mySeatsAreNotSomebodyElses() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.click("1-2")
        // The signal about my own hold is faster than its answer.
        repository.beforeAnswer = { repository.taken.value = setOf("1-2") }
        viewModel.onIntent(SeatsIntent.ContinueClicked)
        runCurrent()

        assertEquals(listOf("1-2"), viewModel.chosen)
        assertEquals(SeatStatusUi.Chosen, viewModel.status("1-2"))

        // I gave them up, and then somebody took one.
        repository.taken.value = emptySet()
        runCurrent()
        repository.taken.value = setOf("1-2")
        runCurrent()
        assertEquals(emptyList(), viewModel.chosen)
    }

    @Test
    fun whenSomebodyWasFasterTheOtherSeatsStay() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.click("1-2", "1-3")
        repository.error = TicketsErrorCodes.SEATS_TAKEN
        repository.beforeAnswer = { repository.taken.value = setOf("1-3") }
        viewModel.onIntent(SeatsIntent.ContinueClicked)
        runCurrent()

        assertEquals(listOf("1-2"), viewModel.chosen)
        assertEquals(Home, navigator.backStack.value.last())
        assertEquals(emptyList(), viewModel.overlays.value.dialogs)
    }

    @Test
    fun aRepeatedTryHasTheSameOrder() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.click("1-2")
        repository.error = "network.unknown"
        repeat(2) {
            viewModel.onIntent(SeatsIntent.ContinueClicked)
            runCurrent()
        }
        viewModel.click("1-3")
        repository.error = TicketsErrorCodes.EVENT_STARTED
        viewModel.onIntent(SeatsIntent.ContinueClicked)
        runCurrent()

        val (first, second, other) = repository.holds.map { it.first }
        assertEquals(first, second)
        assertNotEquals(first, other)
        assertEquals(SeatsDialog.EventStarted, viewModel.overlays.value.dialogs.last())
    }

    @Test
    fun anEventNobodySearchedForIsNotFound() = runTest {
        val viewModel = viewModel("other")
        runCurrent()
        assertIs<ScreenDialog.NotFound>(viewModel.overlays.value.dialogs.single())
    }
}
