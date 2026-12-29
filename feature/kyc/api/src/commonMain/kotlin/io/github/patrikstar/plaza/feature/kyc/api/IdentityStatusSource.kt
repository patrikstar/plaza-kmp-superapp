package io.github.patrikstar.plaza.feature.kyc.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** Whether the bank knows who the signed-in user is; without that it opens no accounts. */
public interface IdentityStatusSource {
    /** Emits nothing until the answer is known, which needs the network once; then follows it. Never fails. */
    public val status: Flow<IdentityStatus>

    /** Asks the bank again. Its answer also comes by itself. */
    public suspend fun refresh(): Outcome<Unit>
}

public enum class IdentityStatus {
    /** Nothing sent yet, or what was sent was rejected. */
    Unconfirmed,
    InReview,
    Confirmed,
}
