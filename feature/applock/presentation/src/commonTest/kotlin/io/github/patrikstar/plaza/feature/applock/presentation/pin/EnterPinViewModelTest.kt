package io.github.patrikstar.plaza.feature.applock.presentation.pin

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.applock.presentation.AppLockFixture
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.AppLockRoute
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferIntent
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsIntent
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
class EnterPinViewModelTest : MainDispatcherTest() {

    private data object Home : Route

    private val navigator = Navigator(Home)

    private fun fixture(pin: String? = null) = AppLockFixture(CoroutineScope(UnconfinedTestDispatcher()), pin)

    private fun AppLockFixture.viewModel(goal: PinGoal): EnterPinViewModel {
        navigator.navigate(AppLockRoute.EnterPin(goal))
        return EnterPinViewModel(goal, appLock, repository, navigator)
    }

    private fun EnterPinViewModel.enter(pin: String) =
        pin.forEach { onIntent(EnterPinIntent.DigitClicked(it.digitToInt())) }

    @Test
    fun aRepeatedPinIsSaved() {
        val fixture = fixture()
        val viewModel = fixture.viewModel(PinGoal.Create)

        viewModel.enter("1379")
        assertEquals(PinStep.Repeat, viewModel.state.value.step)
        assertNull(fixture.repository.pin)
        viewModel.enter("1379")

        assertEquals("1379", fixture.repository.pin)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aDifferentSecondPinStartsOver() {
        val fixture = fixture()
        val viewModel = fixture.viewModel(PinGoal.Create)

        viewModel.enter("1379")
        viewModel.enter("1378")

        assertEquals(EnterPinUiState(PinStep.New, PinEntry(error = PinError.Mismatch)), viewModel.state.value)
        assertNull(fixture.repository.pin)
    }

    @Test
    fun theFirstPinOffersBiometricsWhereTheyExist() {
        val fixture = fixture()
        val viewModel = fixture.viewModel(PinGoal.Create)
        viewModel.onIntent(EnterPinIntent.BiometricsChecked(isAvailable = true))

        viewModel.enter("1379")
        viewModel.enter("1379")
        assertEquals(PinStep.OfferBiometrics, viewModel.state.value.step)
        viewModel.onIntent(EnterPinIntent.BiometricsAccepted)

        assertTrue(fixture.repository.protection.value.isBiometricsOn)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun changingAsksForTheCurrentPinFirst() {
        val fixture = fixture(pin = "1379")
        val viewModel = fixture.viewModel(PinGoal.Change)
        viewModel.onIntent(EnterPinIntent.BiometricsChecked(isAvailable = true))

        viewModel.enter("0000")
        assertEquals(PinEntry(error = PinError.Wrong(attemptsLeft = 4)), viewModel.state.value.pin)
        viewModel.enter("1379")
        assertEquals(PinStep.New, viewModel.state.value.step)
        viewModel.enter("4826")
        viewModel.enter("4826")

        assertEquals("4826", fixture.repository.pin)
        // Whoever changes the PIN has already decided about biometrics.
        assertEquals(Home, navigator.current)
    }

    @Test
    fun turningTheLockOffTakesThePin() {
        val fixture = fixture(pin = "1379")
        val viewModel = fixture.viewModel(PinGoal.TurnOff)

        viewModel.enter("0000")
        assertEquals("1379", fixture.repository.pin)
        viewModel.enter("1379")

        assertFalse(fixture.repository.protection.value.hasPin)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun theOfferLeavesTheBackStack() {
        navigator.navigate(AppLockRoute.Offer)

        LockOfferViewModel(navigator).onIntent(LockOfferIntent.CreatePinClicked)
        assertEquals(listOf(Home, AppLockRoute.EnterPin(PinGoal.Create)), navigator.backStack.value)
    }

    @Test
    fun theSwitchCreatesAPin() {
        val fixture = fixture()

        LockSettingsViewModel(fixture.appLock, fixture.repository, navigator).onIntent(LockSettingsIntent.LockToggled)

        assertEquals(AppLockRoute.EnterPin(PinGoal.Create), navigator.current)
    }
}
