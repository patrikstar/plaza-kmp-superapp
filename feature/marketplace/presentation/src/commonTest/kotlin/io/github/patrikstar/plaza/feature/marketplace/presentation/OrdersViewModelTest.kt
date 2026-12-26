package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderEnder
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderEnderUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrderStatusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The list of what I have bought and sold, and one order of it. */
class OrdersViewModelTest : MainDispatcherTest() {

    private val repository = FakeMarketplaceRepository().apply { orders.value = listOf(PURCHASE) }
    private val directChats = FakeDirectChats()
    private val route = MarketplaceRoute.Order("order")
    private val navigator = Navigator(Home).apply { navigate(MarketplaceRoute.Orders) }

    private fun list() = OrdersViewModel(repository, FakeMoneyFormatter, navigator)

    private fun order(order: Order = PURCHASE): OrderViewModel {
        repository.orders.value = listOf(order)
        navigator.navigate(route)
        return OrderViewModel(route, repository, directChats, FakeMoneyFormatter, { TODAY }, navigator)
    }

    @Test
    fun theListSaysWhereTheNextStepIsMine() {
        val sale = PURCHASE.copy(isMineToSell = true)
        val statuses = listOf(PURCHASE, PURCHASE.copy(status = OrderStatus.HandedOver), sale) +
            sale.copy(status = OrderStatus.HandedOver)
        repository.orders.value = statuses

        assertEquals(listOf(false, true, true, false), list().state.value.orders.map { it.needsMe })
    }

    @Test
    fun anOrderOpensFromTheList() {
        list().onIntent(OrdersIntent.OrderClicked("order"))

        assertEquals(route, navigator.current)
    }

    @Test
    fun theBuyerConfirmsWhatIsHandedOver() {
        val viewModel = order(PURCHASE.copy(status = OrderStatus.HandedOver))
        viewModel.onIntent(OrderIntent.HandOverClicked)
        viewModel.onIntent(OrderIntent.CancelClicked)
        assertNull(viewModel.overlays.value.dialog)

        viewModel.onIntent(OrderIntent.ReceivedClicked)
        assertEquals(OrderDialog.ConfirmReceived("UAH 650000", "Marko"), viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.steps)

        viewModel.onIntent(OrderIntent.ReceivedConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(listOf("confirmReceived order"), repository.steps)
    }

    @Test
    fun theSellerHandsOverAndMayStillCancel() {
        val viewModel = order(PURCHASE.copy(isMineToSell = true))
        viewModel.onIntent(OrderIntent.HandOverClicked)
        repository.orders.value = listOf(PURCHASE.copy(isMineToSell = true, status = OrderStatus.HandedOver))
        // Its step is done already.
        viewModel.onIntent(OrderIntent.HandOverClicked)
        viewModel.onIntent(OrderIntent.ReceivedConfirmed)

        viewModel.onIntent(OrderIntent.CancelClicked)
        assertEquals(OrderDialog.ConfirmCancel(isMineToSell = true), viewModel.overlays.value.dialog)
        viewModel.onIntent(OrderIntent.CancelConfirmed)
        assertEquals(listOf("handOver order", "cancel order"), repository.steps)
    }

    @Test
    fun theBuyerOpensTheLockerOnceTheParcelIsInIt() {
        val shipped = PURCHASE.copy(status = OrderStatus.Shipped, parcel = PARCEL.copy(status = ParcelStatus.InTransit))
        val viewModel = order(shipped)
        viewModel.onIntent(OrderIntent.CollectClicked)
        viewModel.onIntent(OrderIntent.CancelClicked)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.steps)

        assertEquals(OrderStatusUi.Shipped, viewModel.state.value.status)

        repository.orders.value = listOf(shipped.copy(parcel = PARCEL))
        assertEquals(OrderStatusUi.Ready, viewModel.state.value.status)
        viewModel.onIntent(OrderIntent.CollectClicked)
        assertEquals(listOf("collect order"), repository.steps)

        repository.orders.value = listOf(shipped.copy(isMineToSell = true, parcel = PARCEL))
        viewModel.onIntent(OrderIntent.CollectClicked)
        assertEquals(1, repository.steps.size)
    }

    @Test
    fun aParcelShowsItsWayAndWhatIsStillToCome() {
        val viewModel = order(PURCHASE.copy(status = OrderStatus.Shipped, parcel = PARCEL))
        val parcel = viewModel.state.value.parcel!!
        assertEquals("4821 0573 9164", parcel.number)
        assertEquals(listOf("09:05", "18:00", "08:30", null), parcel.steps.map { it.at?.time })
        assertEquals(28, parcel.collectBy?.day)

        val returned = PARCEL.copy(status = ParcelStatus.Returned, collectBy = null)
        repository.orders.value = listOf(PURCHASE.copy(status = OrderStatus.Cancelled, parcel = returned))
        assertEquals(3, viewModel.state.value.parcel?.steps?.size)
    }

    @Test
    fun followsTheOtherPerson() {
        val viewModel = order()
        assertEquals(OrderStatusUi.Paid, viewModel.state.value.status)

        repository.orders.value = listOf(
            PURCHASE.copy(status = OrderStatus.Cancelled, deadline = null, endedBy = OrderEnder.Seller),
        )

        val state = viewModel.state.value
        assertEquals(OrderStatusUi.Cancelled to OrderEnderUi.Seller, state.status to state.endedBy)
        assertEquals(false, state.canCancel)
    }

    @Test
    fun saysWhenTheOtherPersonWasFaster() {
        repository.failure = AppError(MarketplaceErrorCodes.ORDER_MOVED_ON)
        val viewModel = order()
        viewModel.onIntent(OrderIntent.CancelConfirmed)

        assertEquals(OrderDialog.MovedOn, viewModel.overlays.value.dialog)
    }

    @Test
    fun writesToTheOtherPersonAndOpensTheListing() {
        val viewModel = order()
        viewModel.onIntent(OrderIntent.WriteClicked("Hello!"))
        assertEquals(ChatRoute.Conversation("marko-chat", firstText = "Hello!"), navigator.current)

        viewModel.onIntent(OrderIntent.ListingClicked)
        assertEquals(MarketplaceRoute.Listing("bike"), navigator.current)
    }

    @Test
    fun aListingThatIsGoneDoesNotOpen() {
        order(PURCHASE.copy(coverUrl = null)).onIntent(OrderIntent.ListingClicked)

        assertEquals(route, navigator.current)
    }

    @Test
    fun anOrderThatIsNotThereIsNotFound() {
        val viewModel = order(PURCHASE.copy(id = OrderId("another")))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }
}
