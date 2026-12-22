package io.github.patrikstar.plaza.feature.auth.domain

import kotlin.jvm.JvmInline
import kotlin.time.Duration

@JvmInline
public value class ChallengeId(public val value: String)

/**
 * The second sign-in step: a one-time code of [codeLength] digits was sent to [email].
 *
 * @property resendAvailableIn how long a new code can't be requested yet, as of this value's emission.
 */
public data class CodeChallenge(
    val id: ChallengeId,
    val email: String,
    val codeLength: Int,
    val resendAvailableIn: Duration,
)
