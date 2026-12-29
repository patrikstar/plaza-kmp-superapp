package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRateResponse
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRatesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.io.IOException

/** Keeps a ledger and numbers its changes like the real one; checks nothing, those rules are the server's tests. */
internal class FakeAccountsServer : AccountsServer {
    private val accounts = mutableListOf<AccountResponse>()
    private val cards = mutableListOf<CardResponse>()
    private val lines = mutableMapOf<String, TransactionResponse>()
    private var version = 0L
    private var ids = 0

    var pageSize = 200

    /** Every request fails with it. */
    var failure: AppError? = null

    /** Runs once, after the next answer to [changes] was made and before it arrives. */
    var whileAnswering: suspend () -> Unit = {}

    /** What [changes] was asked. */
    val asked = mutableListOf<Long>()

    /** The open connections; each element is a signal. */
    val connections = mutableListOf<Channel<Unit>>()

    override suspend fun changes(after: Long): Outcome<AccountChangesResponse> = answer {
        asked += after
        val changed = lines.values.filter { it.version > after }.sortedBy { it.version }
        val response = AccountChangesResponse(
            version = version,
            accounts = accounts.map { it.copy(balanceMinor = balance(it.id)) },
            cards = cards.toList(),
            transactions = changed.take(pageSize),
            hasMore = changed.size > pageSize,
        )
        val hook = whileAnswering
        whileAnswering = {}
        hook()
        response
    }

    override suspend fun savingsRates(): Outcome<SavingsRatesResponse> =
        answer { SavingsRatesResponse(listOf(SavingsRateResponse("UAH", 1000), SavingsRateResponse("EUR", 200))) }

    override suspend fun openAccount(
        id: AccountId,
        name: String,
        currency: Currency,
        kind: AccountKind,
    ): Outcome<Unit> = answer {
        accounts += AccountResponse(id.value, kind.key, name, "UA21${id.value}", currency.code, 0)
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

    override suspend fun closeCard(id: CardId): Outcome<Unit> = answer {
        val index = cards.indexOfFirst { it.id == id.value }
        val card = cards[index]
        cards[index] = card(card.id, card.accountId, card.isFrozen, card.network, card.name, closedAt = NOW + version)
        version++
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

    fun savings(id: String, currency: String, rateBasisPoints: Int) {
        accounts += AccountResponse(
            id,
            AccountKinds.SAVINGS,
            "Savings",
            "UA21$id",
            currency,
            balanceMinor = 0,
            rateBasisPoints = rateBasisPoints,
        )
        version++
    }

    fun line(
        accountId: String,
        amountMinor: Long,
        title: String,
        at: String? = null,
        kind: String = if (amountMinor > 0) TransactionKinds.PAYMENT_IN else TransactionKinds.PAYMENT_OUT,
        cardId: String? = null,
        payment: LinePayment? = null,
    ) {
        // Zero-padded, so ids sort like the order they were made in.
        val id = "line-${(ids++).toString().padStart(6, '0')}"
        val occurredAt = at?.let { Instant.parse(it).toEpochMilliseconds() } ?: (NOW + ids)
        lines[id] = TransactionResponse(
            id, accountId, amountMinor, kind, title, occurredAt, ++version,
            payment?.id, payment?.status, payment?.purpose, cardId,
        )
    }

    /** The recipient's bank has answered. */
    fun settle(paymentId: String, status: String) {
        val line = lines.values.first { it.paymentId == paymentId }
        lines[line.id] = line.copy(status = status, version = ++version)
    }

    private fun balance(accountId: String) = lines.values.filter { it.accountId == accountId }.sumOf { it.amountMinor }

    private fun card(
        id: String,
        accountId: String,
        isFrozen: Boolean,
        network: String = "visa",
        name: String? = null,
        closedAt: Long? = null,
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
        closedAt = closedAt,
    )

    private inline fun <T> answer(block: () -> T): Outcome<T> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(block())

    companion object {
        val NOW: Long = Instant.parse("2026-12-20T12:00:00Z").toEpochMilliseconds()
    }
}

/** The payment to another person a line belongs to. */
internal data class LinePayment(val id: String, val status: String, val purpose: String? = null)
