package io.github.patrikstar.plaza.feature.tickets.presentation.order

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi
import io.github.patrikstar.plaza.feature.tickets.presentation.moment
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class TicketOrderViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository()

    private fun TestScope.viewModel() =
        TicketOrderViewModel(TicketsRoute.Order("mine"), repository, FakeMoneyFormatter, { moment }, Navigator(Home))
            .also { runCurrent() }

    @Test
    fun theTimesAreThoseOfTheClocksThere() = runTest {
        repository.orders.value = listOf(order("mine"))
        val event = viewModel().state.value.event

        assertEquals(WallTimeUi(DateUi(2027, 1, 3), 6, 30), event?.startsAt)
        assertEquals(WallTimeUi(DateUi(2027, 1, 3), 21, 0), event?.train?.arrivesAt)
        assertEquals(930, event?.train?.minutesOnTheWay)
    }

    @Test
    fun theTicketsCanBeGivenBackUntilTheTrainLeaves() = runTest {
        repository.orders.value = listOf(order("mine"))
        assertTrue(viewModel().state.value.canRefund)

        repository.orders.value = listOf(order("mine", startsIn = (-1).hours))
        val onTheWay = viewModel().state.value
        assertEquals(TicketOrderStatusUi.Coming, onTheWay.status)
        assertFalse(onTheWay.canRefund)

        repository.orders.value = listOf(order("mine", startsIn = (-20).hours))
        assertEquals(TicketOrderStatusUi.Past, viewModel().state.value.status)
    }

    @Test
    fun aRefundIsAskedAbout() = runTest {
        repository.orders.value = listOf(order("mine"))
        val viewModel = viewModel()
        viewModel.onIntent(TicketOrderIntent.RefundClicked)
        val question = viewModel.overlays.value.dialogs.single()
        assertEquals(TicketOrderDialog.ConfirmRefund(viewModel.state.value.total), question)
        assertEquals(emptyList(), repository.done)
        viewModel.onDialogDismissed(question)

        repository.beforeAnswer = { repository.orders.value = listOf(order("mine", OrderStatus.Refunded)) }
        viewModel.onIntent(TicketOrderIntent.RefundConfirmed)
        runCurrent()
        assertEquals(listOf("refund mine"), repository.done)
        assertEquals(TicketOrderStatusUi.Refunded, viewModel.state.value.status)
        assertFalse(viewModel.state.value.canRefund)
    }

    @Test
    fun whyARefundIsNotPossible() = runTest {
        repository.orders.value = listOf(order("mine"))
        val viewModel = viewModel()
        repository.error = TicketsErrorCodes.NO_ACCOUNT
        viewModel.onIntent(TicketOrderIntent.RefundConfirmed)
        runCurrent()
        assertEquals(TicketOrderDialog.NoAccount("UAH"), viewModel.overlays.value.dialogs.single())

        repository.error = TicketsErrorCodes.EVENT_STARTED
        viewModel.onIntent(TicketOrderIntent.RefundConfirmed)
        runCurrent()
        assertEquals(TicketOrderDialog.TooLate, viewModel.overlays.value.dialogs.last())
        assertFalse(viewModel.state.value.canRefund)
    }

    @Test
    fun anUnknownOrderIsAskedForFirst() = runTest {
        repository.beforeAnswer = { repository.orders.value = listOf(order("mine")) }
        assertFalse(viewModel().state.value.isLoading)
        assertEquals(listOf("refresh"), repository.done)

        repository.beforeAnswer = {}
        repository.orders.value = emptyList()
        assertEquals(ScreenDialog.NotFound, viewModel().overlays.value.dialogs.single())
    }
}
