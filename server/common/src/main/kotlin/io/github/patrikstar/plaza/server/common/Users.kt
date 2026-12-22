package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** An account as other features see it. */
data class User(val id: UUID, val name: String, val email: String)

/** Who has an account; `server:auth` implements it, so no other feature reads its tables. */
interface UserDirectory {
    /** However the address is typed: spaces around it and capital letters don't matter. */
    suspend fun findByEmail(email: String): User?

    /** Those of [ids] that exist, by id. */
    suspend fun find(ids: Collection<UUID>): Map<UUID, User>
}
