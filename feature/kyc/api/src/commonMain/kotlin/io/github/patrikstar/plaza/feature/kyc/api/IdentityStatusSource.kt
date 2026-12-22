package io.github.patrikstar.plaza.feature.kyc.api

import kotlinx.coroutines.flow.Flow

/** Whether the bank knows who the signed-in user is; without that it opens no accounts. */
public interface IdentityStatusSource {
    /** Emits nothing until the answer is known, which needs the network once; then follows it. Never fails. */
    public val status: Flow<IdentityStatus>
}

public enum class IdentityStatus {
    /** Nothing sent yet, or what was sent was rejected. */
    Unconfirmed,
    InReview,
    Confirmed,
}
