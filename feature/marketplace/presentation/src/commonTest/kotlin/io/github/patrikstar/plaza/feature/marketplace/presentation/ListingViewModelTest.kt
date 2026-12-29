package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ListingViewModelTest : MainDispatcherTest() {

    private val repository = FakeMarketplaceRepository().apply { listings[BIKE.id] = BIKE }
    private val directChats = FakeDirectChats()
    private val route = MarketplaceRoute.Listing(BIKE.id.value)
    private val navigator = Navigator(Home).apply {
        navigate(MarketplaceRoute.Feed)
        navigate(route)
    }

    private fun viewModel() = ListingViewModel(route, repository, directChats, FakeMoneyFormatter, { TODAY }, navigator)

    @Test
    fun showsTheListing() {
        val state = viewModel().state.value

        assertEquals("City bike" to "UAH 650000", state.title to state.price)
        assertEquals(listOf("full/1", "full/2"), state.photoUrls)
        assertTrue(state.publishedOn!!.isYesterday)
        assertFalse(state.isMine)
    }

    @Test
    fun followsMyChanges() = runTest {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        val viewModel = viewModel()
        repository.listings[BIKE.id] = BIKE.copy(isMine = true, title = "Red bike")
        repository.change()

        assertEquals("Red bike", viewModel.state.value.title)
    }

    @Test
    fun aPullLoadsTheListingAgain() = runTest {
        val viewModel = viewModel()
        repository.listings[BIKE.id] = BIKE.copy(title = "Red bike")
        viewModel.onRefresh()
        advanceUntilIdle()
        assertEquals("Red bike", viewModel.state.value.title)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)

        repository.listings.clear()
        viewModel.onRefresh()
        advanceUntilIdle()
        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun aListingThatIsGoneSaysSo() {
        repository.listings.clear()
        val viewModel = viewModel()

        assertNotNull(viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.isLoading)
    }

    @Test
    fun writingToTheSellerOpensTheirChatWithTheText() {
        viewModel().onIntent(ListingIntent.WriteClicked("Hello!"))

        assertEquals(listOf("marko"), directChats.opened)
        assertEquals(ChatRoute.Conversation("marko-chat", firstText = "Hello!"), navigator.current)
    }

    @Test
    fun nobodyWritesToThemselves() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        viewModel().onIntent(ListingIntent.WriteClicked("Hello!"))

        assertEquals(emptyList(), directChats.opened)
        assertEquals(route, navigator.current)
    }

    @Test
    fun whoeverLeftMeanwhileStaysWhereTheyAre() {
        directChats.onOpen = { navigator.back() }
        viewModel().onIntent(ListingIntent.WriteClicked("Hello!"))

        assertEquals(MarketplaceRoute.Feed, navigator.current)
    }

    @Test
    fun aChatThatDidNotOpenSaysSoAndCanBeRepeated() {
        val viewModel = viewModel()
        directChats.failure = AppError(ClientErrorCodes.NO_CONNECTION)
        viewModel.onIntent(ListingIntent.WriteClicked("Hello!"))
        assertNotNull(viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)

        directChats.failure = null
        viewModel.onIntent(ListingIntent.WriteClicked("Hello!"))
        assertEquals(ChatRoute.Conversation("marko-chat", "Hello!"), navigator.current)
    }

    @Test
    fun onlyMineCanBeTakenDown() {
        val viewModel = viewModel()
        viewModel.onIntent(ListingIntent.TakeDownClicked)
        viewModel.onIntent(ListingIntent.TakeDownConfirmed)
        viewModel.onIntent(ListingIntent.EditClicked)

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)
        assertTrue(BIKE.id in repository.listings)
    }

    @Test
    fun takingDownLeavesWithoutANotFound() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        val viewModel = viewModel()
        viewModel.onIntent(ListingIntent.TakeDownClicked)
        assertEquals(ListingDialog.ConfirmTakeDown("City bike"), viewModel.overlays.value.dialog)

        viewModel.onIntent(ListingIntent.TakeDownConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(MarketplaceRoute.Feed, navigator.current)
    }

    @Test
    fun aFailedTakeDownCanBeRepeated() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        val viewModel = viewModel()
        repository.failure = AppError(ClientErrorCodes.NO_CONNECTION)
        viewModel.onIntent(ListingIntent.TakeDownConfirmed)
        assertNotNull(viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)

        repository.failure = null
        viewModel.onIntent(ListingIntent.TakeDownConfirmed)
        assertEquals(MarketplaceRoute.Feed, navigator.current)
    }

    @Test
    fun myListingsOpenAndFollowChanges() {
        val viewModel = MyListingsViewModel(repository, FakeMoneyFormatter, navigator)
        assertFalse(viewModel.state.value.isLoading)

        repository.mine.value = listOf(summary("bike"))
        assertEquals(listOf("bike"), viewModel.state.value.listings.map { it.id })
    }

    @Test
    fun buyingAsksHowToGetItFirst() {
        viewModel().onIntent(ListingIntent.BuyClicked)

        assertEquals(MarketplaceRoute.Checkout("bike"), navigator.current)
    }

    @Test
    fun aPurchaseLeadsToItsOrderInsteadOfAnotherOne() {
        val viewModel = viewModel()
        repository.orders.value = listOf(PURCHASE)
        assertFalse(viewModel.state.value.canBuy)

        viewModel.onIntent(ListingIntent.BuyClicked)
        assertEquals(route, navigator.current)
        viewModel.onIntent(ListingIntent.OrderClicked)
        assertEquals(MarketplaceRoute.Order("order"), navigator.current)
    }

    @Test
    fun whatIsReservedOrMineCantBeBought() {
        for (listing in listOf(BIKE.copy(status = ListingStatus.Reserved), BIKE.copy(isMine = true))) {
            repository.listings[BIKE.id] = listing
            viewModel().onIntent(ListingIntent.BuyClicked)
            assertEquals(route, navigator.current)
        }
    }

    @Test
    fun mineStaysAsItIsWhileSomebodysMoneyIsHeldForIt() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true, status = ListingStatus.Reserved)
        val viewModel = viewModel()
        viewModel.onIntent(ListingIntent.EditClicked)
        viewModel.onIntent(ListingIntent.TakeDownClicked)
        viewModel.onIntent(ListingIntent.TakeDownConfirmed)

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)
        assertTrue(BIKE.id in repository.listings)
    }

    @Test
    fun saysWhenABuyerWasFasterThanTakingDown() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        repository.failure = AppError(MarketplaceErrorCodes.LISTING_RESERVED)
        val viewModel = viewModel()
        viewModel.onIntent(ListingIntent.TakeDownConfirmed)

        assertEquals(ListingDialog.Reserved, viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)
    }
}
