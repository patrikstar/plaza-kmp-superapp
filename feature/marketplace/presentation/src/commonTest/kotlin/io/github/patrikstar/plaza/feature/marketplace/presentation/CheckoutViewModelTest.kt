package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.marketplace.domain.LockerId
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.CheckoutViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.checkout.DeliveryWayUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutViewModelTest : MainDispatcherTest() {

    private val repository = FakeMarketplaceRepository().apply { listings[BIKE.id] = BIKE }
    private val listing = MarketplaceRoute.Listing(BIKE.id.value)
    private val route = MarketplaceRoute.Checkout(BIKE.id.value)
    private val navigator = Navigator(Home).apply {
        navigate(listing)
        navigate(route)
    }

    private fun viewModel() = CheckoutViewModel(route, repository, FakeMoneyFormatter, navigator)

    private fun CheckoutViewModel.pay(): TransfersRoute.PayHeld {
        onIntent(CheckoutIntent.PayClicked)
        return assertIs<TransfersRoute.PayHeld>(navigator.current)
    }

    @Test
    fun meetingTheSellerNeedsNothingElse() {
        val sheet = viewModel().pay()

        assertEquals("marko" to "Marko", sheet.personId to sheet.personName)
        assertEquals(FixedAmount(6_500_00, "UAH", 2), sheet.amount)
        assertEquals("bike" to "City bike", sheet.heldFor to sheet.title)
        assertNull(sheet.heldTerms)
        assertEquals(emptyList(), repository.lockerSearches)
    }

    @Test
    fun aParcelNeedsALocker() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Locker))
        runCurrent()
        assertFalse(viewModel.state.value.canPay)
        viewModel.onIntent(CheckoutIntent.PayClicked)
        assertEquals(route, navigator.current)

        viewModel.onIntent(CheckoutIntent.LockerSelected(viewModel.state.value.lockers.single()))
        assertEquals("LVI01", viewModel.pay().heldTerms)
        navigator.back()

        // The locker is still chosen, but not used.
        viewModel.onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Meeting))
        assertNull(viewModel.pay().heldTerms)
    }

    @Test
    fun theSearchWaitsForAPauseAndKeepsTheChosenLocker() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Locker))
        runCurrent()
        val chosen = viewModel.state.value.lockers.single()
        viewModel.onIntent(CheckoutIntent.LockerSelected(chosen))

        repository.lockers = listOf(LOCKER.copy(id = LockerId("KYI01"), city = "Kyiv"))
        listOf("K", "Ky", "Kyi").forEach {
            viewModel.onIntent(CheckoutIntent.SearchTextChanged(it))
            advanceTimeBy(100.milliseconds)
        }
        advanceTimeBy(CheckoutViewModel.SEARCH_DELAY)
        runCurrent()

        assertEquals(listOf("", "Kyi"), repository.lockerSearches)
        assertEquals(listOf("LVI01", "KYI01"), viewModel.state.value.lockers.map { it.id })
    }

    @Test
    fun lockersThatDidNotLoadCanBeAskedForAgain() = runTest {
        val viewModel = viewModel()
        repository.failure = AppError(ClientErrorCodes.NO_CONNECTION)
        viewModel.onIntent(CheckoutIntent.WaySelected(DeliveryWayUi.Locker))
        runCurrent()
        assertTrue(viewModel.state.value.haveLockersFailed)

        repository.failure = null
        viewModel.onIntent(CheckoutIntent.LockersRetried)
        runCurrent()
        assertFalse(viewModel.state.value.haveLockersFailed)
        assertEquals(1, viewModel.state.value.lockers.size)
    }

    /** The answer to the first payment may be lost, and a second one must not take the money again. */
    @Test
    fun payingAgainIsTheSamePayment() {
        val viewModel = viewModel()
        val first = viewModel.pay().paymentId
        navigator.back()

        assertEquals(first, viewModel.pay().paymentId)
    }

    @Test
    fun theOrderReplacesTheScreenOnceThePaymentSheetIsClosed() {
        val paymentId = viewModel().pay().paymentId
        repository.orders.value = listOf(PURCHASE.copy(id = OrderId(paymentId)))
        assertIs<TransfersRoute.PayHeld>(navigator.current)

        navigator.back()
        assertEquals(listOf(Home, listing, MarketplaceRoute.Order(paymentId)), navigator.backStack.value)
    }

    @Test
    fun aListingThatIsGoneSaysSo() {
        repository.listings.clear()

        assertNotNull(viewModel().overlays.value.dialog)
    }
}
