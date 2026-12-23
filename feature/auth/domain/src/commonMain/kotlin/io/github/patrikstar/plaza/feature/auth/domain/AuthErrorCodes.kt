package io.github.patrikstar.plaza.feature.auth.domain

/**
 * Auth's ADR-009 codes that a screen has a text for: the same values as in `feature/auth/contract`, which only the data
 * layer sees (ADR-033). An unknown challenge is `CommonErrorCodes.NOT_FOUND`.
 */
public object AuthErrorCodes {
    /** Wrong email or password, deliberately not saying which (ADR-021). At account deletion: wrong password. */
    public const val CREDENTIALS_INVALID: String = "auth.credentials.invalid"
    public const val OTP_INVALID: String = "auth.otp.invalid"
    public const val OTP_EXPIRED: String = "auth.otp.expired"

    /** The challenge is locked: only signing in again gets a new one. */
    public const val OTP_TOO_MANY_ATTEMPTS: String = "auth.otp.too_many_attempts"

    /** The right code was typed too long ago, or a password was already set with it: only a new code helps. */
    public const val PASSWORD_RESET_EXPIRED: String = "auth.password_reset.expired"
    public const val OTP_RESEND_TOO_SOON: String = "auth.otp.resend_too_soon"
}
