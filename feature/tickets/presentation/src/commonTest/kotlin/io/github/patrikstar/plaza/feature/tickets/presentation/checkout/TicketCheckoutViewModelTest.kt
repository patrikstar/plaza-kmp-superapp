package io.github.patrikstar.plaza.feature.tickets.presentation.checkout

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.tickets.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeAccounts
import io.github.patrikstar.plaza.feature.tickets.presentation.FakeTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.Home
import io.github.patrikstar.plaza.feature.tickets.presentation.card
import io.github.patrikstar.plaza.feature.tickets.presentation.moment
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.order
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class TicketCheckoutViewModelTest : MainDispatcherTest() {
    private val repository = FakeTicketsRepository().apply { hold.value = order("mine", OrderStatus.Held) }
    private val checkout = TicketsRoute.Checkout("mine")
    private val navigator = Navigator(Home).apply {
        navigate(TicketsRoute.Search)
        navigate(TicketsRoute.Seats("131"))
        navigate(checkout)
    }

    private fun TestScope.viewModel(): TicketCheckoutViewModel {
        val accounts =
            FakeAccounts(card("euro", Currency.EUR), card("frozen", isFrozen = true), card("a"), card("b"))
        val now = Now { moment + currentTime.milliseconds }
        return TicketCheckoutViewModel(
            checkout,
            repository,
            ObservePayingCards(accounts),
            FakeMoneyFormatter,
            now,
            navigator,
        ).also { runCurrent() }
    }

    private val TicketCheckoutViewModel.dialogs get() = overlays.value.dialogs

    private val paidStack = listOf(Home, TicketsRoute.Search, TicketsRoute.Order("mine"))

    @Test
    fun aCardInTheCurrencyPays() = runTest {
        val viewModel = viewModel()
        assertEquals(listOf("a", "b"), viewModel.state.value.cards.map { it.id })
        assertEquals("a", viewModel.state.value.cardId)

        viewModel.onIntent(TicketCheckoutIntent.CardSelected("b"))
        repository.beforeAnswer = { repository.hold.value = null }
        viewModel.onIntent(TicketCheckoutIntent.PayClicked)
        runCurrent()

        assertEquals(listOf("pay mine from b"), repository.done)
        assertEquals(paidStack, navigator.backStack.value)
        assertEquals(emptyList(), viewModel.dialogs)
    }

    @Test
    fun aRefusedPaymentCanBeTriedAgain() = runTest {
        val viewModel = viewModel()
        listOf(
            TicketsErrorCodes.NOT_ENOUGH_MONEY to TicketCheckoutDialog.NotEnoughMoney,
            TicketsErrorCodes.CARD_FROZEN to TicketCheckoutDialog.CardFrozen,
            TicketsErrorCodes.CARD_UNUSABLE to TicketCheckoutDialog.CardUnusable,
            ClientErrorCodes.NO_CONNECTION to ScreenDialog.NoInternet,
        ).forEach { (code, dialog) ->
            repository.error = code
            viewModel.onIntent(TicketCheckoutIntent.PayClicked)
            runCurrent()
            assertEquals(dialog, viewModel.dialogs.single())
            viewModel.onDialogDismissed(dialog)
        }
        assertEquals(checkout, navigator.backStack.value.last())
    }

    @Test
    fun theTimeRunsOut() = runTest {
        val viewModel = viewModel()
        assertEquals(600, viewModel.state.value.secondsLeft)
        viewModel.onIntent(TicketCheckoutIntent.BackClicked)
        advanceTimeBy(10.minutes + 1.milliseconds)
        runCurrent()

        assertEquals(listOf<ScreenDialog>(TicketCheckoutDialog.TimeOver), viewModel.dialogs)
        viewModel.onIntent(TicketCheckoutIntent.TimeOverConfirmed)
        assertEquals(TicketsRoute.Seats("131"), navigator.backStack.value.last())
    }

    @Test
    fun leavingGivesTheSeatsUp() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(TicketCheckoutIntent.BackClicked)
        assertEquals(listOf<ScreenDialog>(TicketCheckoutDialog.ConfirmLeave), viewModel.dialogs)
        assertEquals(emptyList(), repository.done)

        // Also without a connection: they are free by themselves later.
        repository.error = ClientErrorCodes.NO_CONNECTION
        viewModel.onIntent(TicketCheckoutIntent.LeaveConfirmed)
        runCurrent()
        assertEquals(listOf("give up mine"), repository.done)
        assertEquals(TicketsRoute.Seats("131"), navigator.backStack.value.last())
    }

    @Test
    fun whatIsPaidAlreadyOpens() = runTest {
        val viewModel = viewModel()
        repository.error = TicketsErrorCodes.ALREADY_PAID
        viewModel.onIntent(TicketCheckoutIntent.LeaveConfirmed)
        runCurrent()
        assertEquals(paidStack, navigator.backStack.value)
    }

    @Test
    fun aPaymentWhoseAnswerWasLostOpensTheOrder() = runTest {
        val viewModel = viewModel()
        repository.orders.value = listOf(order("mine"))
        repository.hold.value = null
        runCurrent()
        assertEquals(paidStack, navigator.backStack.value)
        assertEquals(emptyList(), viewModel.dialogs)
    }

    @Test
    fun aHoldThatIsGoneIsOver() = runTest {
        repository.hold.value = null
        val viewModel = viewModel()
        assertEquals(listOf<ScreenDialog>(TicketCheckoutDialog.TimeOver), viewModel.dialogs)
    }
}
