package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** Who people really are; `server:kyc` implements it. */
fun interface VerifiedIdentities {
    /** The full name in the person's document; `null` until their identity is confirmed. */
    suspend fun nameOf(userId: UUID): String?
}
