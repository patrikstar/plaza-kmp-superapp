package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID

/** Loans keep the accounts that pay them and the profile of whoever took them (ADR-055); `server:loans` implements it. */
fun interface OpenLoans {
    /**
     * The currencies of the loans [userId] hasn't paid back. Works inside the caller's transaction, and until its end no new
     * loan can begin.
     */
    fun currenciesOf(userId: UUID): Set<Currency>
}
