package io.github.patrikstar.plaza.feature.auth.presentation.intro

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class IntroViewModelTest : MainDispatcherTest() {

    private val navigator = Navigator(AuthRoute.Intro)
    private var settingsOpened = 0
    private val repository = FakeAuthRepository()
    private val signedIn = mutableListOf<AppEntry>()
    private val viewModel = IntroViewModel(repository, navigator, { settingsOpened++ }, { signedIn += it })

    @Test
    fun logInOpensSignIn() {
        viewModel.onIntent(IntroIntent.LogInClicked)

        assertEquals(listOf(AuthRoute.Intro, AuthRoute.SignIn), navigator.backStack.value)
    }

    @Test
    fun signUpOpensTheForm() {
        viewModel.onIntent(IntroIntent.SignUpClicked)

        assertEquals(listOf(AuthRoute.Intro, AuthRoute.SignUp), navigator.backStack.value)
    }

    @Test
    fun theDemoOpensWhatSignInDoes() {
        viewModel.onIntent(IntroIntent.DemoClicked)

        assertEquals(1, repository.demosStarted)
        assertEquals(listOf(AppEntry.Demo), signedIn)
    }

    @Test
    fun aDemoThatWouldEraseSomeonesDataAsksFirst() {
        repository.hasWaitingData = true

        viewModel.onIntent(IntroIntent.DemoClicked)
        assertEquals(IntroDialog.ConfirmDemo, viewModel.overlays.value.dialog)
        assertEquals(0, repository.demosStarted)

        viewModel.onIntent(IntroIntent.DemoConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(1, repository.demosStarted)
    }

    @Test
    fun aDemoThatDoesNotStartIsAnError() {
        repository.demoError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(IntroIntent.DemoClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(emptyList(), signedIn)
    }

    @Test
    fun theGearOpensSettings() {
        viewModel.onIntent(IntroIntent.SettingsClicked)

        assertEquals(1, settingsOpened)
    }
}
