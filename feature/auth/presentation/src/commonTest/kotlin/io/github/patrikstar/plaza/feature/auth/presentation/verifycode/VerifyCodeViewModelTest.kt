package io.github.patrikstar.plaza.feature.auth.presentation.verifycode

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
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
    private val route = AuthRoute.VerifyCode("challenge-1", CodePurpose.SignIn)
    private val navigator = Navigator(AuthRoute.Intro).apply { navigate(route) }
    private val signedIn = mutableListOf<AppEntry>()
    private val postSignInNavigation = PostSignInNavigation { entry -> signedIn += entry }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(purpose: CodePurpose = CodePurpose.SignIn) =
        VerifyCodeViewModel("challenge-1", purpose, repository, navigator, postSignInNavigation)

    private fun waitSeconds(seconds: Int) {
        scheduler.advanceTimeBy(seconds.seconds)
        scheduler.runCurrent()
    }

    @Test
    fun showsChallengeWithResendCountdown() {
        val state = createViewModel().state.value

        assertFalse(state.isLoading)
        assertEquals("demo@plaza.dev", state.email)
        assertEquals(6, state.codeLength)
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
    fun fullCodeIsVerifiedAtOnceAndSignsIn() {
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("12345"))
        assertTrue(repository.verifiedCodes.isEmpty())

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(listOf("123456"), repository.verifiedCodes)
        assertEquals(listOf(AppEntry.SignIn), signedIn)
    }

    @Test
    fun theCodeOfASignUpStartsANewAccount() {
        createViewModel(CodePurpose.SignUp).onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(listOf(AppEntry.SignUp), signedIn)
    }

    @Test
    fun theCodeOfAResetOpensTheNewPasswordInItsPlace() {
        val viewModel = createViewModel(CodePurpose.PasswordReset)

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(listOf("123456"), repository.verifiedResetCodes)
        assertTrue(repository.verifiedCodes.isEmpty())
        assertEquals(
            listOf(AuthRoute.Intro, AuthRoute.NewPassword("challenge-1", "demo@plaza.dev")),
            navigator.backStack.value,
        )
        assertEquals(emptyList(), signedIn)
        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun aWrongCodeOfAResetStaysOnTheScreen() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_INVALID)
        val viewModel = createViewModel(CodePurpose.PasswordReset)

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))

        assertEquals(CodeError.Invalid, viewModel.state.value.codeError)
        assertEquals(listOf(AuthRoute.Intro, route), navigator.backStack.value)
    }

    @Test
    fun challengeUsedUpByAcceptedCodeIsNotNotFound() {
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("123456"))

        assertEquals(listOf(AppEntry.SignIn), signedIn)
        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun wrongCodeIsShownUntilEdited() {
        repository.verifyError = AppError(AuthErrorCodes.OTP_INVALID)
        val viewModel = createViewModel()

        viewModel.onIntent(VerifyCodeIntent.CodeChanged("000000"))
        assertEquals(CodeError.Invalid, viewModel.state.value.codeError)
        assertEquals(emptyList(), signedIn)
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
    fun lockedChallengeTakesNoMoreInputAndBackLeadsOut() {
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
        assertEquals(listOf<Route>(AuthRoute.Intro), navigator.backStack.value)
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
