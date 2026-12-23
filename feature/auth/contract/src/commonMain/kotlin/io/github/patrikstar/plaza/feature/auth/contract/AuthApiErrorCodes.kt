package io.github.patrikstar.plaza.feature.auth.contract

/** Error codes of [AuthApi] and [ProfileApi] (the ADR-009 catalog). */
public object AuthApiErrorCodes {
    /** 401 at sign-in, deliberately not saying whether the email or the password is wrong; 403 at account deletion. */
    public const val CREDENTIALS_INVALID: String = "auth.credentials.invalid"
    public const val OTP_INVALID: String = "auth.otp.invalid"
    public const val OTP_EXPIRED: String = "auth.otp.expired"

    /** The challenge is locked: only signing in again gets a new one. */
    public const val OTP_TOO_MANY_ATTEMPTS: String = "auth.otp.too_many_attempts"
    public const val OTP_RESEND_TOO_SOON: String = "auth.otp.resend_too_soon"

    /** The permission to set a new password was used, is too old or never existed: only a new code helps. */
    public const val PASSWORD_RESET_EXPIRED: String = "auth.password_reset.expired"

    /** The session is over; only signing in again helps. */
    public const val SESSION_EXPIRED: String = "auth.session.expired"
    public const val SESSION_REVOKED: String = "auth.session.revoked"

    /** The access token is missing, wrong or expired: refresh it. Also a refresh token that isn't one. */
    public const val TOKEN_INVALID: String = "auth.token.invalid"

    /** A field code: it isn't in [ProfileResponse.editable]. */
    public const val PROFILE_FIELD_LOCKED: String = "auth.profile.field_locked"

    /** A field code: the person is younger than [SignUpRules.MIN_AGE_YEARS]. */
    public const val TOO_YOUNG: String = "auth.sign_up.too_young"
}
