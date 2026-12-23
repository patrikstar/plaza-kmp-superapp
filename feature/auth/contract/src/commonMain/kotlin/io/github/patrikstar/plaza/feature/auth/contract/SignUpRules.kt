package io.github.patrikstar.plaza.feature.auth.contract

/** What the server accepts in a [SignUpRequest], so the app can say it before sending. Lengths are of the Kotlin string. */
public object SignUpRules {
    /** Of the first and of the last name. */
    public const val MAX_NAME_LENGTH: Int = 50

    /** The same as for the identity check: a younger person couldn't get an account in the bank. */
    public const val MIN_AGE_YEARS: Int = 18

    /** E.164 allows 15 digits with the country code; no country has numbers shorter than eight. */
    public const val MIN_PHONE_DIGITS: Int = 8
    public const val MAX_PHONE_DIGITS: Int = 15
    public const val MAX_EMAIL_LENGTH: Int = 254
    public const val MIN_PASSWORD_LENGTH: Int = 8

    /** Hashing is slow on purpose; without a limit a huge password is an attack. */
    public const val MAX_PASSWORD_LENGTH: Int = 128
}
