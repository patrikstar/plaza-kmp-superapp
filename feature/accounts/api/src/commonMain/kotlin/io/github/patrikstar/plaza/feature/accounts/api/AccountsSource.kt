package io.github.patrikstar.plaza.feature.accounts.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * My accounts, cards and their ledger, to read (ADR-029, ADR-047). The server has them and calculates the money (ADR-036);
 * the device keeps a copy, so everything here is there offline, too.
 */
public interface AccountsSource {
    /**
     * Every open current account with its balance, as [AccountRules.inDisplayOrder] has them; follows every change. Until the
     * first copy is here it is asked for, and the flow fails when that does: "not loaded" is never shown as "no accounts".
     */
    public fun observeAccounts(): Flow<List<BankAccount>>

    /** The open savings in the same order; empty when there are none. */
    public fun observeSavings(): Flow<List<SavingsAccount>>

    /** Accounts of any kind that were closed, the last closed first. Only their history is left. */
    public fun observeClosedAccounts(): Flow<List<BankAccount>>

    /** Every open card of an open account, in the bank's order: those of one account, the oldest first. */
    public fun observeCards(): Flow<List<BankCard>>

    /**
     * Up to [limit] transactions of the account matching [query], newest first, after [after] (`null`: from the
     * newest). Fails when the query's amounts aren't in the account's currency.
     */
    public suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage>

    /** Emits whenever the account's history changes, so loaded pages can be reloaded. */
    public fun observeHistoryChanges(accountId: AccountId): Flow<Unit>

    /** Brings what changed on the server here, for whoever has just moved money. Changes also come by themselves. */
    public suspend fun refresh(): Outcome<Unit>
}
