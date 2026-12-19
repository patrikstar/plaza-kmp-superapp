package io.github.patrikstar.plaza.feature.auth.presentation.verifycode

import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes

/**
 * The second sign-in step: the one-time code sent to [email] (ADR-021). A full code is checked as soon as it is
 * typed. A locked challenge ([CodeError.TooManyAttempts]) takes no more input: the way out is Back, to sign in again.
 *
 * @property resendSecondsLeft counts down to `0`; then [canResend] turns on.
 * @property demoCode the code itself when the local fake backend sent it (ADR-021), shown as a hint.
 */
public data class VerifyCodeUiState(
    /** No challenge yet: the UI shows a skeleton. */
    val isLoading: Boolean = true,
    val email: String = "",
    val codeLength: Int = 0,
    val code: String = "",
    val codeError: CodeError? = null,
    val resendSecondsLeft: Int = 0,
    val canResend: Boolean = false,
    val demoCode: String? = null,
    val canSubmit: Boolean = false,
) {
    val isLocked: Boolean get() = codeError == CodeError.TooManyAttempts
}

/** [code]: the ADR-009 code the backend rejected the code with. */
public enum class CodeError(public val code: String) {
    Invalid(AuthErrorCodes.OTP_INVALID),

    /** A new code fixes it: Resend. */
    Expired(AuthErrorCodes.OTP_EXPIRED),
    TooManyAttempts(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS),
}

public sealed interface VerifyCodeIntent {
    /** Any text: non-digits are dropped and it is cut to the code length. */
    public data class CodeChanged(val code: String) : VerifyCodeIntent
    public data object SubmitClicked : VerifyCodeIntent
    public data object ResendClicked : VerifyCodeIntent

    /** The toolbar's back arrow, and the way out of a locked challenge. */
    public data object BackClicked : VerifyCodeIntent
}

public sealed interface VerifyCodeEffect
