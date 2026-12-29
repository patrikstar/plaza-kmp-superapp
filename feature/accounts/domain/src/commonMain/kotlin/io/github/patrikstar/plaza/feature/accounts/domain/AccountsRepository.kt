package io.github.patrikstar.plaza.feature.accounts.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow

/**
 * [AccountsSource] with what only this feature does: it opens and closes accounts, and issues, freezes and closes cards. Whatever
 * changes something needs the network, and shows here before it returns.
 *
 * Failures are [Outcome.Failure] with an ADR-009 code, never exceptions; a missing account or card is
 * `CommonErrorCodes.NOT_FOUND`.
 */
public interface AccountsRepository : AccountsSource {
    /** `null` when there is no such card, or it is closed, alone or with its account. */
    public fun observeCard(id: CardId): Flow<BankCard?>

    /** One line of the ledger, `null` when there is none with this id. */
    public fun observeTransaction(id: TransactionId): Flow<BankTransaction?>

    /**
     * Opens an account; cards for it come from [issueCard]. [id] is a new UUID, the same one for a retry. Fails with
     * [AccountsErrorCodes.CURRENCY_TAKEN] or [AccountsErrorCodes.IDENTITY_REQUIRED].
     */
    public suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit>

    /** What savings opened now would earn a year, in hundredths of a percent. Asks the server. */
    public suspend fun savingsRates(): Outcome<Map<Currency, Int>>

    /**
     * Opens savings (ADR-055), with [id] as in [openAccount]. Fails with [AccountsErrorCodes.CURRENCY_TAKEN],
     * [AccountsErrorCodes.CURRENT_REQUIRED] or [AccountsErrorCodes.IDENTITY_REQUIRED].
     */
    public suspend fun openSavings(id: AccountId, name: String, currency: Currency): Outcome<Unit>

    /**
     * Closes an empty account and its cards for good; its history stays. Closing it again changes nothing. Fails with
     * [AccountsErrorCodes.NOT_EMPTY], [AccountsErrorCodes.PAYMENT_PENDING], [AccountsErrorCodes.SAVINGS_OPEN] or
     * [AccountsErrorCodes.LOAN_OPEN]. Savings needn't be empty: their money and what it has earned go to the current account
     * in the same currency.
     */
    public suspend fun closeAccount(id: AccountId): Outcome<Unit>

    /**
     * Issues one more card for the account; it works at once. [id] is a new UUID, the same one for a retry. [name] is
     * `null` or follows [CardRules]. Fails with [AccountsErrorCodes.IDENTITY_REQUIRED].
     */
    public suspend fun issueCard(id: CardId, accountId: AccountId, network: CardNetwork, name: String?): Outcome<Unit>

    public suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit>

    /**
     * Closes the card for good. The money stays on its account, and what the card paid stays in the history. Closing it again
     * changes nothing.
     */
    public suspend fun closeCard(id: CardId): Outcome<Unit>
}
