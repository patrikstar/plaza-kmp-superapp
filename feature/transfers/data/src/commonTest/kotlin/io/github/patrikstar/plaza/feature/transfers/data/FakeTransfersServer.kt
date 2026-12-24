package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentCode
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlin.time.Instant
import kotlinx.coroutines.awaitCancellation

/** Remembers transfers and numbers their changes like the real one; checks nothing, those rules are the server's tests. */
internal class FakeTransfersServer : TransfersServer {
    private val payments = mutableMapOf<String, Pair<Long, PaymentResponse>>()
    private val personTransfers = mutableMapOf<String, Pair<Long, PersonTransferResponse>>()
    private val recipients = mutableListOf<RecipientResponse>()
    private var version = 0L

    /** Every request fails with it. */
    var failure: AppError? = null

    /** Every write is refused with it. */
    var writeFailure: AppError? = null

    /** Runs once, after the next answer to [changes] was made and before it arrives. */
    var whileAnswering: suspend () -> Unit = {}

    val transfers = mutableListOf<TransferRequest>()

    override suspend fun changes(after: Long): Outcome<TransferChangesResponse> = answer {
        val response = TransferChangesResponse(
            version = version,
            payments = payments.values.filter { it.first > after }.map { it.second },
            personTransfers = personTransfers.values.filter { it.first > after }.map { it.second },
            recipients = recipients.sortedByDescending { it.lastUsedAt },
            hasMore = false,
        )
        val hook = whileAnswering
        whileAnswering = {}
        hook()
        response
    }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> =
        answer { ExchangeRate.parse(from, to, "0.0206") }

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = write { transfers += request }

    override suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode> = answer { PaymentCode(length = 6) }

    override suspend fun pay(request: PaymentRequest): Outcome<Unit> = write {
        val recipient = RecipientAccountDto(request.recipientAccount.kind().key, request.recipientAccount.storedValue())
        if (request.saveRecipient) recipients += RecipientResponse(request.recipientName, recipient, NOW)
        put(
            PaymentResponse(
                id = request.key.value,
                accountId = request.from.value,
                recipientName = request.recipientName,
                recipient = recipient,
                amountMinor = request.amount.amountMinor,
                currency = request.amount.currency.code,
                status = PaymentStatuses.PENDING,
                purpose = request.purpose,
                reference = request.reference,
                sentAt = NOW,
            ),
        )
    }

    override suspend fun personCurrencies(personId: String): Outcome<Set<String>> = answer { setOf("UAH") }

    override suspend fun requestMoney(request: MoneyRequest): Outcome<Unit> = write {
        put(
            PersonTransferResponse(
                id = request.key.value,
                kind = PersonTransferKinds.REQUEST,
                payerId = request.payerId,
                receiverId = ME,
                amountMinor = request.amount.amountMinor,
                currency = request.amount.currency.code,
                status = PersonTransferStatuses.OPEN,
            ),
        )
    }

    override suspend fun decline(id: TransferId): Outcome<Unit> =
        write { answerRequest(id.value, PersonTransferStatuses.DECLINED) }

    override suspend fun cancel(id: TransferId): Outcome<Unit> =
        write { answerRequest(id.value, PersonTransferStatuses.CANCELLED) }

    override suspend fun listen(onChange: suspend () -> Unit) {
        onChange()
        awaitCancellation()
    }

    fun put(transfer: PersonTransferResponse) {
        personTransfers[transfer.id] = ++version to transfer
    }

    fun answerRequest(id: String, status: String) = put(personTransfers.getValue(id).second.copy(status = status))

    fun forgetRecipients() {
        recipients.clear()
        version++
    }

    /** The recipient's bank answers. */
    fun settle(paymentId: String, isRejected: Boolean = false) = put(
        payments.getValue(paymentId).second.copy(
            status = if (isRejected) PaymentStatuses.REJECTED else PaymentStatuses.COMPLETED,
            rejection = PaymentResponse.REJECTION_ACCOUNT_CLOSED.takeIf { isRejected },
            settledAt = NOW + 1,
        ),
    )

    private fun put(payment: PaymentResponse) {
        payments[payment.id] = ++version to payment
    }

    private inline fun write(block: () -> Unit): Outcome<Unit> =
        writeFailure?.let { Outcome.Failure(it) } ?: answer(block)

    private inline fun <T> answer(block: () -> T): Outcome<T> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(block())

    companion object {
        const val ME = "me"
        val NOW: Long = Instant.parse("2026-12-20T12:00:00Z").toEpochMilliseconds()
    }
}
