package io.github.patrikstar.plaza.feature.accounts.presentation.card

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.VISA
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

    private val repository = FakeAccountsRepository()
    private val navigator = Navigator(Home).apply { navigate(AccountsRoute.CardDetails(VISA.id.value)) }

    private fun viewModel(cardId: String = VISA.id.value) =
        CardDetailsViewModel(cardId, repository, FakeMoneyFormatter, navigator, openBank = {
            navigator.replaceAll(listOf(Home))
        })

    @Test
    fun opensWithTheDetailsMasked() {
        val state = viewModel().state.value

        assertFalse(state.isRevealed)
        assertEquals("•••• 1111", state.face?.number)
        assertEquals("•••", state.face?.cvv)
        assertEquals("Everyday" to "UAH", state.accountName to state.currencyCode)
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

        assertEquals(AccountsRoute.AccountHistory(VISA.accountId.value), navigator.current)
    }

    @Test
    fun closingAsksFirstAndThenOpensTheBank() {
        val viewModel = viewModel()

        viewModel.onIntent(CardDetailsIntent.CloseClicked)
        assertEquals(listOf<ScreenDialog>(CardDetailsDialog.ConfirmClose("1111")), viewModel.overlays.value.dialogs)
        assertEquals(listOf(VISA), repository.cards.value)

        viewModel.onIntent(CardDetailsIntent.CloseConfirmed)
        assertEquals(emptyList(), repository.cards.value)
        assertEquals(emptyList(), viewModel.overlays.value.dialogs)
        assertEquals<Any?>(Home, navigator.current)
    }

    @Test
    fun aCardThatCouldNotBeClosedStays() {
        repository.closeCardOutcomes += Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        val viewModel = viewModel()

        viewModel.onIntent(CardDetailsIntent.CloseConfirmed)

        assertEquals(1, viewModel.overlays.value.dialogs.size)
        assertEquals<Any?>(AccountsRoute.CardDetails(VISA.id.value), navigator.current)
        // The next try works.
        viewModel.onIntent(CardDetailsIntent.CloseConfirmed)
        assertEquals<Any?>(Home, navigator.current)
    }

    @Test
    fun aMissingCardIsNotFound() {
        val viewModel = viewModel(cardId = "missing")

        assertEquals(listOf<ScreenDialog>(ScreenDialog.NotFound), viewModel.overlays.value.dialogs)
    }
}
