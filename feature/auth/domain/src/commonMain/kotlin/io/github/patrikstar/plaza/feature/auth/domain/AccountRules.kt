package io.github.patrikstar.plaza.feature.auth.domain

/** The server's limits for a new account: the same values as in `feature/auth/contract`, like [AuthErrorCodes]. */
public object AccountRules {
    /** Of the first and of the last name. */
    public const val MAX_NAME_LENGTH: Int = 50
    public const val MIN_AGE_YEARS: Int = 18
    public const val MIN_PHONE_DIGITS: Int = 8
    public const val MAX_PHONE_DIGITS: Int = 15
    public const val MAX_EMAIL_LENGTH: Int = 254
    public const val MIN_PASSWORD_LENGTH: Int = 8
    public const val MAX_PASSWORD_LENGTH: Int = 128
}
