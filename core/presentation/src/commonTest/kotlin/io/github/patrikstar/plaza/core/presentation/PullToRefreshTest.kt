package io.github.patrikstar.plaza.core.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PullToRefreshTest {

    private val noConnection = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun aQuickAnswerStillShowsTheSpinnerForAMoment() = runTest {
        val viewModel = RefreshViewModel()

        viewModel.onRefresh()
        advanceTimeBy(499)
        assertTrue(viewModel.overlays.value.isRefreshing)

        advanceTimeBy(2)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun theSpinnerWaitsForASlowAnswerAndAnotherPullDoesNothing() = runTest {
        val answer = CompletableDeferred<Outcome<Unit>>()
        val viewModel = RefreshViewModel { answer.await() }

        viewModel.onRefresh()
        advanceTimeBy(5_000)
        viewModel.onRefresh()
        assertTrue(viewModel.overlays.value.isRefreshing)
        assertEquals(1, viewModel.refreshes)

        answer.complete(Outcome.Success(Unit))
        assertFalse(viewModel.overlays.value.isRefreshing)
    }

    @Test
    fun aFailureIsToldOnceAndLeavesTheContent() = runTest {
        val viewModel = RefreshViewModel { noConnection }

        viewModel.onRefresh()
        advanceUntilIdle()

        val error = assertNotNull(viewModel.overlays.value.refreshError)
        assertTrue(error.isNoConnection)
        assertFalse(viewModel.overlays.value.isRefreshing)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals("content", viewModel.state.value)

        viewModel.onRefreshErrorShown(error)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun theNextPullTakesTheOldMessageAway() = runTest {
        val viewModel = RefreshViewModel { noConnection }
        viewModel.onRefresh()
        advanceUntilIdle()

        viewModel.onRefresh()

        assertNull(viewModel.overlays.value.refreshError)
    }

    @Test
    fun withoutContentAPullLoadsItAgain() = runTest {
        val viewModel = RefreshViewModel(firstLoadFails = true)
        assertNotNull(viewModel.overlays.value.contentError)

        viewModel.onRefresh()

        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
        assertEquals("content", viewModel.state.value)
        assertEquals(0, viewModel.refreshes)
    }
}

private class RefreshViewModel(
    firstLoadFails: Boolean = false,
    private val answer: suspend () -> Outcome<Unit> = { Outcome.Success(Unit) },
) : MviViewModel<String, Nothing, Nothing>("") {
    var refreshes = 0
    private var loads = 0

    init {
        flow {
            if (firstLoadFails && loads++ == 0) error("boom")
            emit("content")
        }.observeScreenContent(onBack = null) { reduce { it } }
    }

    override fun onIntent(intent: Nothing) = Unit

    override suspend fun refreshContent(): Outcome<Unit> {
        refreshes++
        return answer()
    }
}
