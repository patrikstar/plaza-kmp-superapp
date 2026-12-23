package io.github.patrikstar.plaza.feature.auth.presentation.verifycode

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

public class VerifyCodeViewModel internal constructor(
    @InjectedParam private val challengeId: String,
    @InjectedParam private val purpose: CodePurpose,
    private val repository: AuthRepository,
    private val navigator: Navigator,
    private val postSignInNavigation: PostSignInNavigation,
) : MviViewModel<VerifyCodeUiState, VerifyCodeIntent, VerifyCodeEffect>(VerifyCodeUiState()) {

    private val id = ChallengeId(challengeId)
    private var isBusy = false
    private var isVerifying = false
    private var resendCountdown: Job? = null

    init {
        // Gone after a restart (the challenge lives in memory): Not found → Back to sign in.
        repository.observeChallenge(id).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { challenge ->
                when {
                    challenge != null -> onChallenge(challenge)
                    // An accepted code uses the challenge up before verifyCode returns: that `null` is success, not
                    // a missing challenge. A real miss during verification comes back as NOT_FOUND from the call.
                    !isVerifying -> showNotFound()
                }
            },
        )
    }

    override fun onIntent(intent: VerifyCodeIntent) {
        when (intent) {
            is VerifyCodeIntent.CodeChanged -> changeCode(intent.code)
            VerifyCodeIntent.SubmitClicked -> verify()
            VerifyCodeIntent.ResendClicked -> resend()
            VerifyCodeIntent.BackClicked -> navigator.back()
        }
    }

    /** Emitted again after a resend, with the new code's cooldown. */
    private fun onChallenge(challenge: CodeChallenge) {
        updateForm {
            copy(
                isLoading = false,
                email = challenge.email,
                codeLength = challenge.codeLength,
            )
        }
        startResendCountdown(challenge.resendAvailableIn)
    }

    private fun changeCode(input: String) {
        val form = currentState
        if (form.isLocked || form.isLoading) return
        val code = input.filter { it in '0'..'9' }.take(form.codeLength)
        if (code == form.code) return
        updateForm { copy(code = code, codeError = null) }
        if (code.length == form.codeLength) verify()
    }

    private fun verify() {
        if (!currentState.canSubmit) return
        val code = currentState.code
        isVerifying = true
        runBusy {
            var isAccepted = false
            try {
                sendCode(code)
                    .onSuccess {
                        isAccepted = true
                        openNext()
                    }
                    .onError(::onCodeRejected)
            } finally {
                // Stays set after success: the screen is leaving, and a late `null` must not open Not found on the way.
                isVerifying = isAccepted
            }
        }
    }

    private suspend fun sendCode(code: String): Outcome<Unit> = when (purpose) {
        CodePurpose.SignIn, CodePurpose.SignUp -> repository.verifyCode(id, code)
        CodePurpose.PasswordReset -> repository.verifyResetCode(id, code)
    }

    private fun openNext() {
        when (purpose) {
            CodePurpose.SignIn -> postSignInNavigation.open(AppEntry.SignIn)
            CodePurpose.SignUp -> postSignInNavigation.open(AppEntry.SignUp)
            // Instead of this screen: the code is used up, so Back leads to asking for a new one.
            CodePurpose.PasswordReset ->
                navigator.replaceCurrent(AuthRoute.NewPassword(challengeId, currentState.email))
        }
    }

    private fun resend() {
        if (!currentState.canResend || isBusy) return
        runBusy {
            repository.resendCode(id)
                .onSuccess { updateForm { copy(code = "", codeError = null) } }
                .onError(::onCodeRejected)
        }
    }

    private fun onCodeRejected(error: AppError) {
        val codeError = CodeError.entries.firstOrNull { it.code == error.code }
        when {
            codeError != null -> updateForm { copy(codeError = codeError) }
            error.code == CommonErrorCodes.NOT_FOUND -> showNotFound()
            else -> showError(error)
        }
    }

    private fun runBusy(block: suspend () -> Unit) {
        isBusy = true
        updateForm { this }
        launchWithLoading {
            try {
                block()
            } finally {
                isBusy = false
                updateForm { this }
            }
        }
    }

    private fun startResendCountdown(wait: Duration) {
        resendCountdown?.cancel()
        resendCountdown = viewModelScope.launch {
            var secondsLeft = wait.inWholeSecondsRoundedUp()
            while (secondsLeft > 0) {
                updateForm { copy(resendSecondsLeft = secondsLeft) }
                delay(1.seconds)
                secondsLeft--
            }
            updateForm { copy(resendSecondsLeft = 0) }
        }
    }

    private fun updateForm(change: VerifyCodeUiState.() -> VerifyCodeUiState) {
        reduce {
            val form = change()
            val isReady = !form.isLoading && !form.isLocked && !isBusy
            form.copy(
                // A rejected code is sent again only after an edit: resending it would just burn an attempt.
                canSubmit = isReady && form.code.length == form.codeLength && form.codeError == null,
                canResend = isReady && form.resendSecondsLeft == 0,
            )
        }
    }

    private fun Duration.inWholeSecondsRoundedUp(): Int = ((inWholeMilliseconds + 999) / 1000).toInt()
}
