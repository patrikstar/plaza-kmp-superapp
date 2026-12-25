package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** Hears of money between two people, sent or asked for (ADR-047): `server:chat` shows it in their conversation. */
fun interface PersonTransferListener {
    /**
     * Called again until it returns without an error, also after a restart, so it must be repeatable by [transferId].
     *
     * @param authorId who sent the money or asked for it.
     */
    suspend fun onPersonTransfer(transferId: UUID, authorId: UUID, otherId: UUID)
}
