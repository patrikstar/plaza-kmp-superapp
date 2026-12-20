package io.github.patrikstar.plaza.feature.banking.presentation.card

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.banking.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.VISA
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailsViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository()
    private val navigator = Navigator(Home).apply { navigate(BankingRoute.CardDetails(VISA.id.value)) }

    private fun viewModel(cardId: String = VISA.id.value) =
        CardDetailsViewModel(cardId, repository, FakeMoneyFormatter, navigator)

    @Test
    fun opensWithTheDetailsMasked() {
        val state = viewModel().state.value

        assertFalse(state.isRevealed)
        assertEquals("•••• 1111", state.face?.number)
        assertEquals("•••", state.face?.cvv)
        assertEquals("Everyday", state.accountName)
        assertEquals("UAH 1000000", state.balance)
    }

    @Test
    fun showsTheDetailsOnRequestAndHidesThemAgain() {
        val viewModel = viewModel()

        viewModel.onIntent(CardDetailsIntent.RevealToggled)
        assertEquals("4111 1111 1111 1111", viewModel.state.value.face?.number)
        assertEquals("417", viewModel.state.value.face?.cvv)

        viewModel.onIntent(CardDetailsIntent.RevealToggled)
        assertEquals("•••• 1111", viewModel.state.value.face?.number)
    }

    @Test
    fun theDetailsHideOnTheirOwn() = runTest {
        // Main on this test's clock, so the delay can be skipped.
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = viewModel()
        viewModel.onIntent(CardDetailsIntent.RevealToggled)

        advanceTimeBy(CardDetailsViewModel.REVEAL_DURATION - 1.seconds)
        assertTrue(viewModel.state.value.isRevealed)
        advanceTimeBy(2.seconds)

        assertFalse(viewModel.state.value.isRevealed)
        assertEquals("•••", viewModel.state.value.face?.cvv)
    }

    @Test
    fun freezesAndUnfreezesTheCard() = runTest {
        val viewModel = viewModel()

        viewModel.effects.test {
            viewModel.onIntent(CardDetailsIntent.FreezeToggled)
            assertEquals(CardDetailsEffect.FreezeChanged(isFrozen = true), awaitItem())
            assertTrue(viewModel.state.value.face!!.isFrozen)

            viewModel.onIntent(CardDetailsIntent.FreezeToggled)
            assertEquals(CardDetailsEffect.FreezeChanged(isFrozen = false), awaitItem())
        }
    }

    @Test
    fun theHistoryIsTheCardsAccount() {
        viewModel().onIntent(CardDetailsIntent.HistoryClicked)

        assertEquals(BankingRoute.AccountHistory(VISA.accountId.value), navigator.current)
    }

    @Test
    fun aMissingCardIsNotFound() {
        val viewModel = viewModel(cardId = "missing")

        assertEquals(listOf<ScreenDialog>(ScreenDialog.NotFound), viewModel.overlays.value.dialogs)
    }
}
