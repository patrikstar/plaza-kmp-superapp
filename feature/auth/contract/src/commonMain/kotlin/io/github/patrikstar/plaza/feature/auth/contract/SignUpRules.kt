package io.github.patrikstar.plaza.feature.auth.contract

/**
 * What the server accepts in a [SignUpRequest], so the app can say it before sending. Names and birth dates
 * follow the kernel's `PersonRules`, phone numbers and countries its `PhoneNumber` and `Country`. Lengths are of the Kotlin string.
 */
public object SignUpRules {
    public const val MAX_EMAIL_LENGTH: Int = 254
    public const val MIN_PASSWORD_LENGTH: Int = 8

    /** Hashing is slow on purpose; without a limit a huge password is an attack. */
    public const val MAX_PASSWORD_LENGTH: Int = 128
}
