package io.github.patrikstar.plaza.server.common

import java.util.UUID

/**
 * Keeps what others still need when a person deletes their profile (ADR-053); the rest goes with the profile's row in the
 * database. `server:split` implements it.
 */
interface DeletedProfilesListener {
    /**
     * Works inside the transaction that deletes [userId], before it does.
     *
     * @param name of the person: it can't be looked up any more afterwards.
     * @return the users who are affected: tell them with [announce].
     */
    fun onDeleting(userId: UUID, name: String): Set<UUID>

    /** After the transaction: whoever hears of the change must find it. */
    fun announce(userIds: Set<UUID>)
}
