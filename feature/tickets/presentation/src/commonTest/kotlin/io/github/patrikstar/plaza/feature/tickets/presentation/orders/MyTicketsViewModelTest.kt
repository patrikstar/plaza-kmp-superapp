package io.github.patrikstar.plaza.feature.tickets.presentation.orders

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.moment
import io.github.patrikstar.plaza.feature.tickets.presentation.order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class MyTicketsViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository()

    private fun viewModel() = MyTicketsViewModel(repository, { moment }, Navigator(Home))

    @Test
    fun whatIsNextAndWhatWasLastAreFirst() = runTest {
        repository.orders.value = listOf(
            order("in a week", startsIn = 168.hours),
            order("returned", OrderStatus.Refunded, startsIn = 40.hours),
            order("tomorrow"),
            order("yesterday", startsIn = (-30).hours),
            order("long ago", startsIn = (-900).hours),
        )
        val viewModel = viewModel()
        runCurrent()

        val state = viewModel.state.value
        assertEquals(listOf("tomorrow", "in a week"), state.coming.map { it.id })
        assertEquals(listOf("returned", "yesterday", "long ago"), state.past.map { it.id })
    }

    @Test
    fun noTickets() = runTest {
        val viewModel = viewModel()
        runCurrent()
        assertTrue(viewModel.state.value.isEmpty)
    }
}
