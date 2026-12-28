package io.github.patrikstar.plaza.server.auth

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The numbers of ADR-021 and ADR-033 in one place; what a sign-up may contain is in `SignUpRules`. */
internal object AuthRules {
    const val CODE_LENGTH = 6
    val CODE_LIFETIME = 5.minutes
    val RESEND_COOLDOWN = 30.seconds
    const val MAX_FAILED_CODES = 5

    /** An expired challenge can still get a new code; after this it is deleted. */
    val CHALLENGE_LIFETIME = 1.days

    val ACCESS_TOKEN_LIFETIME = 15.minutes

    /** Since the last refresh: a session in use never ends. */
    val SESSION_LIFETIME = 30.days

    /** How long the previous refresh token still works, for an app that never got the answer with the new one. */
    val REFRESH_GRACE = 30.seconds

    /** How long a right code from a password reset email lets its owner think of a password. */
    val RESET_PERMISSION_LIFETIME = 10.minutes

    const val MAX_DEVICE_NAME_LENGTH = 100
}

/** What is counted per email, each on its own: limits guessing and flooding a mailbox. */
internal enum class AttemptKind(val max: Int, val window: Duration) {
    /** Sign-ins, sign-ups, their new codes, password changes and account deletions. */
    SIGN_IN(max = 10, window = 15.minutes),

    /** Stricter: here the code is all there is to guess, no password stands before it (ADR-043). */
    RESET(max = 5, window = 1.hours),
}
