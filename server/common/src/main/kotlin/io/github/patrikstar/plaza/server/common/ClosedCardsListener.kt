package io.github.patrikstar.plaza.server.common

import java.util.UUID

/**
 * Whoever charges cards by itself hears when some close, alone or with their account (ADR-046 Amendment 1);
 * `server:subscriptions` implements it.
 */
interface ClosedCardsListener {
    /**
     * Works inside the transaction that closes [cardIds], while the money of their owner is locked: both are kept, or
     * neither is.
     *
     * @return whether anything has changed: tell the owner with [announce].
     */
    fun onClosed(cardIds: Set<UUID>): Boolean

    /** After the transaction: whoever hears of the change must find it. */
    fun announce(owner: UUID)
}
