package io.github.patrikstar.plaza.feature.auth.presentation.verifycode

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class VerifyCodeViewModelTest {

    private val scheduler = TestCoroutineScheduler()
    private val repository = FakeAuthRepository()
    private val route = AuthRoute.VerifyCode("challenge-1")
    private val navigator = Navigator(AuthRoute.SignIn).apply { navigate(route) }
    private var homeOpened = 0
    private val postSignInNavigation = PostSignInNavigation { homeOpened++ }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = VerifyCodeViewModel("challenge-1", repository, navigator, postSignInNavigation)

    private fun waitSeconds(seconds: Int) {
        scheduler.advanceTimeBy(seconds.seconds)
        scheduler.runCurrent()
    }

    @Test
    fun showsChallengeWithResendCountdown() {
        repository.challenge.value = repository.challenge.value?.copy(demoCode = "123456")

        val state = createViewModel().state.value

        assertFalse(state.isLoading)
        assertEquals("demo@plaza.dev", state.email)
        assertEquals(6, state.codeLength)
        assertEquals("123456", state.demoCode)
        assertEquals(30, state.resendSecondsLeft)
        assertFalse(state.canResend)
        assertFalse(state.canSubmit)
    }

    @Test
    fun resendTurnsOnWhenCountdownEnds() {
        val viewModel = createViewModel()

        waitSeconds(29)
        assertEquals(1, viewModel.state.value.resendSecondsLeft)
        assertFalse(viewModel.state.value.canResend)

        waitSeconds(1)
        assertEquals(0, viewModel.state.value.resendSecondsLeft)
        assertTrue(viewModel.state.value.canResend)
    }

    @Test
    fun partialCooldownIsRoundedUp() {
        repository.challenge.value = repository.challenge.value?.copy(resendAvailableIn = 2.5.seconds)

        assertEquals(3, createViewModel().state.value.resendSecondsLeft)
    }

    @Test
    fun codeKeepsOnlyDigitsUpToLength() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_INVALID)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("12 a3"))
        assertEquals("123", viewModel.state.value.code)

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123-456-789"))
        assertEquals("123456", viewModel.state.value.code)
    }

    @Test
    fun fullCodeIsVerifiedAtOnceAndOpensHome() {
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("12345"))
        assertTrue(repository.verifiedCodes.isEmpty())

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(listOf("123456"), repository.verifiedCodes)
        assertEquals(1, homeOpened)
    }

    @Test
    fun challengeUsedUpByAcceptedCodeIsNotNotFound() {
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(1, homeOpened)
        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun wrongCodeIsShownUntilEdited() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_INVALID)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))
        assertEquals(CodeError.Invalid, viewModel.state.value.codeError)
        assertEquals(0, homeOpened)
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("00000"))
        assertNull(viewModel.state.value.codeError)
    }

    @Test
    fun expiredCodeAsksForResend() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_EXPIRED)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))

        assertEquals(CodeError.Expired, viewModel.state.value.codeError)
    }

    @Test
    fun lockedChallengeTakesNoMoreInputAndBackLeadsToSignIn() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
        val viewModel = createViewModel()
        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))
        waitSeconds(30)

        assertTrue(viewModel.state.value.isLocked)
        assertFalse(viewModel.state.value.canResend)
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("11111"))
        assertEquals("000000", viewModel.state.value.code)

        viewModel.onIntent(VerifyCodeIntent.BackClicked)
        assertEquals(listOf(AuthRoute.SignIn), navigator.backStack.value)
    }

    @Test
    fun resendClearsCodeAndRestartsCountdown() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_EXPIRED)
        val viewModel = createViewModel()
        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))
        waitSeconds(30)

        viewModel.onIntent(VerifyCodeIntent.ResendClicked)

        assertEquals(1, repository.resendCount)
        assertEquals("", viewModel.state.value.code)
        assertNull(viewModel.state.value.codeError)
        assertEquals("new-1", viewModel.state.value.demoCode)
        assertEquals(30, viewModel.state.value.resendSecondsLeft)
        assertFalse(viewModel.state.value.canResend)
    }

    @Test
    fun resendDuringCooldownIsIgnored() {
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.ResendClicked)

        assertEquals(0, repository.resendCount)
    }

    @Test
    fun unknownChallengeIsNotFound() {
        repository.challenge.value = null

        val viewModel = createViewModel()

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun challengeGoneOnVerifyIsNotFound() {
        repository.verifyError = AppError(CommonErrorCodes.NOT_FOUND)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun otherFailuresAreDialogsAndKeepTheCode() {
        repository.verifyError = AppError(CommonErrorCodes.UNKNOWN)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertNull(viewModel.state.value.codeError)
        assertTrue(viewModel.state.value.canSubmit)
    }
}
