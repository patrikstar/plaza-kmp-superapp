package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** What a profile has to do with the identity check (ADR-044); `server:kyc` implements it. */
interface IdentityChecks {
    /** `true` while the check is in review and after its approval: the bank was told. A rejected one can be corrected. */
    suspend fun isSent(userId: UUID): Boolean

    /** An application that isn't sent yet shows the profile's country. */
    suspend fun profileChanged(userId: UUID)
}
