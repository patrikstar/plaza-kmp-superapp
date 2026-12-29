package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlinx.coroutines.flow.Flow

/**
 * Everything that moves money (ADR-047). The server makes the transfers (ADR-036); the device keeps a copy of payments,
 * recipients and money between users, so everything `observe…` shows is there offline, too. Whatever moves money needs the
 * network, and shows here and on the accounts before it returns.
 *
 * Failures are [Outcome.Failure] with an ADR-009 code, never exceptions.
 */
public interface TransfersRepository : TransferCards {
    /** What a transfer sent now converts at. */
    public suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate>

    /**
     * Moves money between two of my accounts: both ledger lines or neither. Idempotent by
     * [TransferRequest.key]: sending the same request again succeeds without moving money twice; the same key with
     * different details fails with [TransfersErrorCodes.IDEMPOTENCY_CONFLICT]. Fails with
     * [TransfersErrorCodes.INSUFFICIENT_FUNDS] when the source account holds less than the debit, and with
     * [TransfersErrorCodes.RATE_CHANGED] when the quote's rate is out of date.
     */
    public suspend fun transfer(request: TransferRequest): Outcome<Unit>

    /** People I sent money to and kept, the most recently paid first (ADR-030). */
    public fun observeRecipients(): Flow<List<Recipient>>

    /** `null` when there is no such payment. Follows its status: pending, then completed or rejected. */
    public fun observePayment(id: PaymentId): Flow<Payment?>

    /** Brings what changed on the server here, on the accounts too. Changes also come by themselves. */
    public suspend fun refresh(): Outcome<Unit>

    /**
     * Emails me the one-time code that [request] needs ([PaymentConfirmation]); a new one replaces the old. It fits this
     * account, recipient and amount only. Fails like [sendPayment] when the payment couldn't be sent.
     */
    public suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode>

    /**
     * Sends money to another person (ADR-030): somebody in Plaza has it at once, another bank takes a while. Idempotent
     * by [PaymentRequest.key], like [transfer]. Fails with [TransfersErrorCodes.RECIPIENT_NOT_FOUND],
     * [TransfersErrorCodes.RECIPIENT_CURRENCY], [TransfersErrorCodes.SAME_ACCOUNT],
     * [TransfersErrorCodes.INSUFFICIENT_FUNDS], [TransfersErrorCodes.REQUEST_CLOSED], [TransfersErrorCodes.HOLD_REFUSED]
     * or a code error.
     */
    public suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId>

    /** The ISO 4217 codes of the accounts another user has: what they can receive, and be asked for. */
    public suspend fun personCurrencies(personId: String): Outcome<Set<String>>

    /** Asks another user for money. Idempotent by [MoneyRequest.key], like [transfer]. */
    public suspend fun requestMoney(request: MoneyRequest): Outcome<Unit>
}
