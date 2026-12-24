package io.github.patrikstar.plaza.feature.accounts.presentation.navigation

/** Opens what belongs to Transfers, which knows Accounts and not the other way round (ADR-047): the app graph implements it. */
public interface OpenTransfers {
    /** A transfer to another account of mine. */
    public fun transfer(fromAccountId: String)

    /** The payment to a person that a line of the ledger belongs to. */
    public fun payment(paymentId: String)
}
