package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.server.common.User
import io.github.patrikstar.plaza.server.common.UserDirectory
import java.util.UUID

internal class AuthUserDirectory(private val store: AuthStore) : UserDirectory {

    override suspend fun findByEmail(email: String): User? =
        store.transaction { findUser(normalizeEmail(email)) }?.toUser()

    override suspend fun find(ids: Collection<UUID>): Map<UUID, User> =
        store.transaction { findUsers(ids) }.associate { it.id to it.toUser() }

    private fun UserRecord.toUser() = User(id, name, email)
}
