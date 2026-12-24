package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.banking.contract.AccountKinds
import io.github.patrikstar.plaza.feature.banking.contract.AccountResponse
import io.github.patrikstar.plaza.feature.banking.contract.CardResponse
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.banking.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.banking.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.io.IOException

/** Keeps a ledger and numbers its changes like the real one; checks nothing, those rules are the server's tests. */
internal class FakeBankingServer : BankingServer {
    private val accounts = mutableListOf<AccountResponse>()
    private val cards = mutableListOf<CardResponse>()
    private val recipients = mutableListOf<RecipientResponse>()
    private val lines = mutableMapOf<String, TransactionResponse>()
    private var version = 0L
    private var ids = 0

    var pageSize = 200

    /** Every request fails with it. */
    var failure: AppError? = null

    /** Every transfer is refused with it. */
    var transferFailure: AppError? = null

    /** Runs once, after the next answer to [changes] was made and before it arrives. */
    var whileAnswering: suspend () -> Unit = {}

    /** What [changes] was asked. */
    val asked = mutableListOf<Long>()

    /** The open connections; each element is a signal. */
    val connections = mutableListOf<Channel<Unit>>()

    override suspend fun changes(after: Long): Outcome<ChangesResponse> = answer {
        asked += after
        val changed = lines.values.filter { it.version > after }.sortedBy { it.version }
        val response = ChangesResponse(
            version = version,
            accounts = accounts.map { it.copy(balanceMinor = balance(it.id)) },
            cards = cards.toList(),
            recipients = recipients.sortedByDescending { it.lastUsedAt },
            transactions = changed.take(pageSize),
            hasMore = changed.size > pageSize,
        )
        val hook = whileAnswering
        whileAnswering = {}
        hook()
        response
    }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> =
        answer { ExchangeRate.parse(from, to, "0.0206") }

    override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> = answer {
        accounts += AccountResponse(id.value, AccountKinds.CURRENT, name, "UA21${id.value}", currency.code, 0)
        version++
    }

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> = answer {
        val index = accounts.indexOfFirst { it.id == id.value }
        accounts[index] = accounts[index].copy(closedAt = NOW + version)
        version++
    }

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> = answer {
        cards += card(id.value, accountId.value, isFrozen = false, network = network.key, name = name)
        version++
    }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> {
        val index = cards.indexOfFirst { it.id == id.value }
        if (index < 0) return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        return answer {
            val card = cards[index]
            cards[index] = card(card.id, card.accountId, isFrozen, card.network, card.name)
            version++
        }
    }

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = answer {
        transferFailure?.let { return Outcome.Failure(it) }
        line(
            request.from.value,
            -request.quote.debit.amountMinor,
            name(request.to),
            kind = TransactionKinds.TRANSFER_OUT,
        )
        line(
            request.to.value,
            request.quote.credit.amountMinor,
            name(request.from),
            kind = TransactionKinds.TRANSFER_IN,
        )
    }

    override suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode> = answer { PaymentCode(length = 6) }

    override suspend fun pay(request: PaymentRequest): Outcome<Unit> = answer {
        val recipient = RecipientAccountDto(request.recipientAccount.kind().key, request.recipientAccount.storedValue())
        if (request.saveRecipient) recipients += RecipientResponse(request.recipientName, recipient, NOW)
        pay(
            request.from.value,
            PaymentResponse(
                id = request.key.value,
                recipientName = request.recipientName,
                recipient = recipient,
                amountMinor = request.amount.amountMinor,
                status = PaymentStatuses.PENDING,
                purpose = request.purpose,
                reference = request.reference,
                sentAt = NOW,
            ),
        )
    }

    override suspend fun listen(onChange: suspend () -> Unit) {
        failure?.let { throw IOException(it.code) }
        val signals = Channel<Unit>(Channel.UNLIMITED).also { connections += it }
        onChange()
        for (signal in signals) onChange()
        throw IOException("The connection is lost")
    }

    /** With a card. */
    fun account(id: String, name: String, currency: String, kind: String = AccountKinds.CURRENT) {
        accounts += AccountResponse(id, kind, name, "UA21$id", currency, balanceMinor = 0)
        cards += card("card-$id", id, isFrozen = false)
        version++
    }

    fun recipient(name: String, iban: String, lastUsedAt: Long) {
        recipients += RecipientResponse(name, RecipientAccountDto(RecipientAccountDto.KIND_IBAN, iban), lastUsedAt)
        version++
    }

    fun forgetRecipients() {
        recipients.clear()
        version++
    }

    fun line(
        accountId: String,
        amountMinor: Long,
        title: String,
        at: String? = null,
        kind: String = if (amountMinor > 0) TransactionKinds.PAYMENT_IN else TransactionKinds.PAYMENT_OUT,
        payment: PaymentResponse? = null,
        cardId: String? = null,
    ) {
        // Zero-padded, so ids sort like the order they were made in.
        val id = "line-${(ids++).toString().padStart(6, '0')}"
        val occurredAt = at?.let { Instant.parse(it).toEpochMilliseconds() } ?: (NOW + ids)
        lines[id] = TransactionResponse(id, accountId, amountMinor, kind, title, occurredAt, ++version, payment, cardId)
    }

    fun pay(accountId: String, payment: PaymentResponse) {
        line(
            accountId,
            -payment.amountMinor,
            payment.recipientName,
            kind = TransactionKinds.PAYMENT_OUT,
            payment = payment,
        )
    }

    /** The recipient's bank answers. */
    fun settle(paymentId: String, isRejected: Boolean = false) {
        val line = lines.values.first { it.payment?.id == paymentId }
        val settled = line.payment!!.copy(
            status = if (isRejected) PaymentStatuses.REJECTED else PaymentStatuses.COMPLETED,
            rejection = PaymentResponse.REJECTION_ACCOUNT_CLOSED.takeIf { isRejected },
            settledAt = NOW + 1,
        )
        lines[line.id] = line.copy(payment = settled, version = ++version)
        if (isRejected) {
            line(
                line.accountId,
                settled.amountMinor,
                settled.recipientName,
                kind = TransactionKinds.REFUND,
                payment = settled,
            )
        }
    }

    private fun balance(accountId: String) = lines.values.filter { it.accountId == accountId }.sumOf { it.amountMinor }

    private fun name(id: AccountId) = accounts.first { it.id == id.value }.name

    private fun card(
        id: String,
        accountId: String,
        isFrozen: Boolean,
        network: String = "visa",
        name: String? = null,
    ) = CardResponse(
        id = id,
        accountId = accountId,
        network = network,
        number = "4111111111111111",
        expiryMonth = 8,
        expiryYear = 2029,
        cvv = "417",
        holder = "DMYTRO",
        isFrozen = isFrozen,
        name = name,
    )

    private inline fun <T> answer(block: () -> T): Outcome<T> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(block())

    companion object {
        val NOW: Long = Instant.parse("2026-12-20T12:00:00Z").toEpochMilliseconds()
    }
}
