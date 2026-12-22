package io.github.patrikstar.plaza.feature.auth.contract

/** What the server accepts in a [SignUpRequest], so the app can say it before sending. Lengths are of the Kotlin string. */
public object SignUpRules {
    public const val MAX_NAME_LENGTH: Int = 50
    public const val MAX_EMAIL_LENGTH: Int = 254
    public const val MIN_PASSWORD_LENGTH: Int = 8

    /** Hashing is slow on purpose; without a limit a huge password is an attack. */
    public const val MAX_PASSWORD_LENGTH: Int = 128
}
