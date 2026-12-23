package io.github.patrikstar.plaza.feature.applock.presentation.lock

import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.applock.presentation.AppLockFixture
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class LockViewModelTest : MainDispatcherTest() {

    private suspend fun TestScope.lockedApp(): Pair<AppLockFixture, LockViewModel> {
        val fixture = AppLockFixture(backgroundScope, pin = "1379")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { fixture.appLock.run() }
        fixture.appLock.start()
        return fixture to LockViewModel(fixture.appLock)
    }

    private fun LockViewModel.enter(pin: String) = pin.forEach { onIntent(LockIntent.DigitClicked(it.digitToInt())) }

    @Test
    fun theFirstStateIsAlreadyLocked() = runTest {
        val (_, viewModel) = lockedApp()

        assertEquals(LockStage.Locked, viewModel.state.value.stage)
    }

    @Test
    fun theFourthDigitOfTheRightPinOpens() = runTest {
        val (_, viewModel) = lockedApp()

        viewModel.enter("137")
        assertEquals(PinEntry(enteredDigits = 3), viewModel.state.value.pin)
        viewModel.enter("9")

        assertEquals(LockStage.Open, viewModel.state.value.stage)
    }

    @Test
    fun aWrongPinSaysHowManyAttemptsAreLeftUntilTheNextDigit() = runTest {
        val (_, viewModel) = lockedApp()

        viewModel.enter("0000")
        assertEquals(PinEntry(error = PinError.Wrong(attemptsLeft = 4)), viewModel.state.value.pin)

        viewModel.enter("1")
        assertEquals(PinEntry(enteredDigits = 1), viewModel.state.value.pin)
    }

    @Test
    fun backspaceTakesTheLastDigitBack() = runTest {
        val (_, viewModel) = lockedApp()

        viewModel.enter("138")
        viewModel.onIntent(LockIntent.BackspaceClicked)
        viewModel.enter("79")

        assertEquals(LockStage.Open, viewModel.state.value.stage)
    }

    @Test
    fun biometricsOpen() = runTest {
        val (_, viewModel) = lockedApp()

        viewModel.onIntent(LockIntent.BiometricsAccepted)

        assertEquals(LockStage.Open, viewModel.state.value.stage)
    }

    @Test
    fun aForgottenPinAsksAndThenEndsTheSession() = runTest {
        val (fixture, viewModel) = lockedApp()

        viewModel.onIntent(LockIntent.ForgotPinClicked)
        assertEquals(LockDialog.ConfirmForgotPin, viewModel.overlays.value.dialog)
        viewModel.onIntent(LockIntent.ForgotPinConfirmed)
        runCurrent()

        assertNull(viewModel.overlays.value.dialog)
        assertFalse(fixture.session.isActive.value)
        assertEquals(LockStage.Open, viewModel.state.value.stage)
    }
}
