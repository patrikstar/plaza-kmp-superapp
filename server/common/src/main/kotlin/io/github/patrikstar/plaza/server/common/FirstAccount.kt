package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** Gives a person whose identity is confirmed their first bank account; `server:banking` implements it. */
fun interface FirstAccount {
    /**
     * Opens the account [id] in [currency] (ISO 4217) with a card in [holderName]. Does nothing for someone who has an
     * account, so it can be repeated.
     */
    suspend fun open(userId: UUID, id: UUID, currency: String, holderName: String)
}
