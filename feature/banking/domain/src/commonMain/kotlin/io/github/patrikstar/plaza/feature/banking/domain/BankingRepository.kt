package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlinx.coroutines.flow.Flow

/**
 * My accounts, cards and their ledger (ADR-029). The server has them and calculates the money (ADR-036); the device keeps
 * a copy, so everything `observe…` and [transactionsPage] show is there offline, too. Whatever changes something needs the
 * network, and shows here before it returns.
 *
 * Failures are [Outcome.Failure] with an ADR-009 code, never exceptions; a missing account or card is
 * `CommonErrorCodes.NOT_FOUND`.
 */
public interface BankingRepository {
    /**
     * Every open account with its balance, as [AccountRules.inDisplayOrder] has them; follows every change. Until the
     * first copy is here it is asked for, and the flow fails when that does: "not loaded" is never shown as "no accounts".
     */
    public fun observeAccounts(): Flow<List<BankAccount>>

    /** Those that were closed, the last closed first. Only their history is left. */
    public fun observeClosedAccounts(): Flow<List<BankAccount>>

    /** Every card of an open account, in the bank's order: those of one account, the oldest first. */
    public fun observeCards(): Flow<List<BankCard>>

    /** `null` when there is no such card, or its account is closed. */
    public fun observeCard(id: CardId): Flow<BankCard?>

    /**
     * Opens an account; cards for it come from [issueCard]. [id] is a new UUID, the same one for a retry. Fails with
     * [BankingErrorCodes.CURRENCY_TAKEN] or [BankingErrorCodes.IDENTITY_REQUIRED].
     */
    public suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit>

    /**
     * Closes an empty account and its cards for good; its history stays. Closing it again changes nothing. Fails with
     * [BankingErrorCodes.NOT_EMPTY] or [BankingErrorCodes.PAYMENT_PENDING].
     */
    public suspend fun closeAccount(id: AccountId): Outcome<Unit>

    /**
     * Issues one more card for the account; it works at once. [id] is a new UUID, the same one for a retry. [name] is
     * `null` or follows [CardRules]. Fails with [BankingErrorCodes.IDENTITY_REQUIRED].
     */
    public suspend fun issueCard(id: CardId, accountId: AccountId, network: CardNetwork, name: String?): Outcome<Unit>

    public suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit>

    /**
     * Up to [limit] transactions of the account matching [query], newest first, after [after] (`null`: from the
     * newest). Fails with [BankingErrorCodes.CURRENCY_MISMATCH] when the query's amounts aren't in the account's
     * currency.
     */
    public suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage>

    /** Emits whenever the account's history changes, so loaded pages can be reloaded. */
    public fun observeHistoryChanges(accountId: AccountId): Flow<Unit>

    /** What a transfer sent now converts at. */
    public suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate>

    /**
     * Moves money between two of my accounts: both ledger lines or neither. Idempotent by
     * [TransferRequest.key]: sending the same request again succeeds without moving money twice; the same key with
     * different details fails with [BankingErrorCodes.IDEMPOTENCY_CONFLICT]. Fails with
     * [BankingErrorCodes.INSUFFICIENT_FUNDS] when the source account holds less than the debit, and with
     * [BankingErrorCodes.RATE_CHANGED] when the quote's rate is out of date.
     */
    public suspend fun transfer(request: TransferRequest): Outcome<Unit>

    /** People I sent money to and kept, the most recently paid first (ADR-030). */
    public fun observeRecipients(): Flow<List<Recipient>>

    /** `null` when there is no such payment. Follows its status: pending, then completed or rejected. */
    public fun observePayment(id: PaymentId): Flow<Payment?>

    /**
     * Emails me the one-time code that [request] needs ([PaymentConfirmation]); a new one replaces the old. It fits this
     * account, recipient and amount only. Fails like [sendPayment] when the payment couldn't be sent.
     */
    public suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode>

    /**
     * Sends money to another person (ADR-030): somebody in Plaza has it at once, another bank takes a while. Idempotent
     * by [PaymentRequest.key], like [transfer]. Fails with [BankingErrorCodes.RECIPIENT_NOT_FOUND],
     * [BankingErrorCodes.RECIPIENT_CURRENCY], [BankingErrorCodes.SAME_ACCOUNT],
     * [BankingErrorCodes.INSUFFICIENT_FUNDS] or a code error.
     */
    public suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId>
}
