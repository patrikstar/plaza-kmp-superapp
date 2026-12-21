package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * My accounts, cards and their ledger, kept on the device (ADR-029). The demo accounts are added on first use.
 *
 * Failures are [Outcome.Failure] with an ADR-009 code, never exceptions; a missing account or card is
 * `CommonErrorCodes.NOT_FOUND`.
 */
public interface BankingRepository {
    /** Every account with its balance, in the bank's order; follows every change. */
    public fun observeAccounts(): Flow<List<BankAccount>>

    /** Every card, in the bank's order. */
    public fun observeCards(): Flow<List<BankCard>>

    /** `null` when there is no such card. */
    public fun observeCard(id: CardId): Flow<BankCard?>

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

    /**
     * Moves money between two of my accounts in one database transaction: both ledger lines or neither. Idempotent by
     * [TransferRequest.key]: sending the same request again succeeds without moving money twice; the same key with
     * different details fails with [BankingErrorCodes.IDEMPOTENCY_CONFLICT]. Fails with
     * [BankingErrorCodes.INSUFFICIENT_FUNDS] when the source account holds less than the debit.
     */
    public suspend fun transfer(request: TransferRequest): Outcome<Unit>

    /** People I sent money to and kept, the most recently paid first (ADR-030). */
    public fun observeRecipients(): Flow<List<Recipient>>

    /** `null` when there is no such payment. Follows its status: pending, then completed or rejected. */
    public fun observePayment(id: PaymentId): Flow<Payment?>

    /**
     * Makes the one-time code that a payment with [key] needs ([PaymentConfirmation]); a new one replaces the old.
     * Shown on screen in this demo ([PaymentCode.demoCode]).
     */
    public suspend fun requestPaymentCode(key: TransferKey): Outcome<PaymentCode>

    /**
     * Sends money to another person (ADR-030): checks the code if the amount needs one, the recipient's account and
     * the balance, then takes the amount from the account in one transaction and leaves the payment pending for the
     * recipient's bank. Idempotent by [PaymentRequest.key], like [transfer]. Fails with
     * [BankingErrorCodes.RECIPIENT_NAME_REQUIRED], [BankingErrorCodes.RECIPIENT_CURRENCY],
     * [BankingErrorCodes.CURRENCY_MISMATCH], [BankingErrorCodes.INSUFFICIENT_FUNDS] or a code error.
     */
    public suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId>
}
