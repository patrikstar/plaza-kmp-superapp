package io.github.patrikstar.plaza.core.presentation

import app.cash.turbine.test
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MviViewModelTest {

    // viewModelScope runs on Dispatchers.Main.immediate. There is no main thread in unit tests,
    // so Main is replaced with a test dispatcher (works on JVM and iOS alike).
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateIsExposedImmediately() {
        val viewModel = CounterViewModel()

        assertEquals(CounterState(count = 0), viewModel.state.value)
    }

    @Test
    fun intentReducesState() = runTest {
        val viewModel = CounterViewModel()

        viewModel.state.test {
            assertEquals(0, awaitItem().count)

            viewModel.onIntent(CounterIntent.Increment)
            assertEquals(1, awaitItem().count)

            viewModel.onIntent(CounterIntent.Increment)
            assertEquals(2, awaitItem().count)
        }
    }

    @Test
    fun effectSentBeforeCollectionIsNotLost() = runTest {
        val viewModel = CounterViewModel()

        // Nobody collects effects yet — like an effect fired during rotation or before SwiftUI's `.task {}` starts.
        viewModel.onIntent(CounterIntent.Reset)

        viewModel.effects.test {
            assertEquals(CounterEffect.ShowMessage("Counter reset"), awaitItem())
        }
        assertEquals(0, viewModel.state.value.count)
    }

    @Test
    fun effectIsDeliveredOnlyOnce() = runTest {
        val viewModel = CounterViewModel()
        viewModel.onIntent(CounterIntent.Reset)

        viewModel.effects.test {
            awaitItem()
        }
        // A second collector (e.g. after re-subscription) must not replay the consumed effect.
        viewModel.effects.test {
            expectNoEvents()
        }
    }

    @Test
    fun failingFlowReportsErrorInsteadOfCrashing() = runTest {
        val viewModel = CounterViewModel(
            source = flow {
                emit(5)
                throw IllegalStateException("source failed")
            },
        )

        assertEquals(5, viewModel.state.value.count)
        assertIs<IllegalStateException>(viewModel.lastError)
    }
}

private data class CounterState(val count: Int)

private sealed interface CounterIntent {
    data object Increment : CounterIntent
    data object Reset : CounterIntent
}

private sealed interface CounterEffect {
    data class ShowMessage(val text: String) : CounterEffect
}

private class CounterViewModel(
    source: Flow<Int>? = null,
) : MviViewModel<CounterState, CounterIntent, CounterEffect>(CounterState(count = 0)) {

    var lastError: Throwable? = null

    init {
        source?.collectInViewModelScope(
            onError = { lastError = it },
            onValue = { value -> reduce { copy(count = value) } },
        )
    }

    override fun onIntent(intent: CounterIntent) {
        when (intent) {
            CounterIntent.Increment -> reduce { copy(count = count + 1) }
            CounterIntent.Reset -> {
                reduce { copy(count = 0) }
                emit(CounterEffect.ShowMessage("Counter reset"))
            }
        }
    }
}
