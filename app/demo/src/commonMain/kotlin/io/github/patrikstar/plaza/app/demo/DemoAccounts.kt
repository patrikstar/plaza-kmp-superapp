package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionStatuses
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Iban
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.datetime.TimeZone

/** Accounts, cards and their history as in `server/accounts`, for one customer (ADR-036, ADR-047). */
internal class DemoAccounts(private val clock: Clock, timeZone: TimeZone, private val happen: Happen) {
    private val accounts = LinkedHashMap<String, AccountResponse>()
    private val cards = LinkedHashMap<String, CardResponse>()
    private val lines = LinkedHashMap<String, TransactionResponse>()
    private var version = 0L

    /** Told the ids, also of the cards that go with their account. */
    var onCardsClosed: (Set<String>) -> Unit = {}

    init {
        val story = DemoAccountsStory(clock.now(), timeZone)
        story.accounts.forEach { accounts[it.id] = it }
        story.cards.forEach { cards[it.id] = it }
        story.lines.sortedBy { it.occurredAt }.forEach { save(it) }
    }

    fun answer(request: DemoRequest): DemoAnswer {
        val resource = request.path.getOrNull(RESOURCE) ?: return DemoAnswer.notFound
        return when (resource) {
            "changes" ->
                DemoAnswer.ok(AccountChangesResponse.serializer(), changes(request.query["after"]?.toLong() ?: 0))
            "cards" -> {
                val id = request.path.getOrNull(CARD) ?: return DemoAnswer.notFound
                when (request.path.getOrNull(CARD + 1)) {
                    "frozen" -> freeze(id, request.read(CardFrozenRequest.serializer()).isFrozen)
                    "closed" -> closeCard(id)
                    else -> issueCard(id, request.read(IssueCardRequest.serializer()))
                }
            }
            else -> if (request.path.getOrNull(RESOURCE + 1) == "closed") {
                closeAccount(resource)
            } else {
                openAccount(resource, request.read(OpenAccountRequest.serializer()))
            }
        }
    }

    fun findOpen(id: String): AccountResponse? = accounts[id]?.takeIf { it.closedAt == null }

    fun findOpenIn(currency: String): AccountResponse? =
        accounts.values.firstOrNull { it.closedAt == null && it.currency == currency }

    /** An open one. */
    fun findCard(id: String): CardResponse? = cards[id]?.takeIf { it.closedAt == null }

    /** Moves money into the account, or out of it, and tells the app. */
    @OptIn(ExperimentalUuidApi::class)
    fun add(
        accountId: String,
        amountMinor: Long,
        kind: String,
        title: String,
        payment: DemoLinePayment? = null,
        card: CardResponse? = null,
        categoryKey: String? = null,
    ) {
        save(
            TransactionResponse(
                id = Uuid.random().toString(),
                accountId = accountId,
                amountMinor = amountMinor,
                kind = kind,
                title = title,
                occurredAt = clock.now().toEpochMilliseconds(),
                version = 0,
                paymentId = payment?.id,
                status = payment?.status,
                purpose = payment?.purpose,
                cardId = card?.id,
                categoryKey = categoryKey,
            ),
        )
        tellTheApp()
    }

    /** The other bank has answered: the payment's line follows. */
    fun settle(paymentId: String, status: String) {
        val line = lines.values.first { it.paymentId == paymentId }
        lines[line.id] = line.copy(status = status, version = ++version)
        tellTheApp()
    }

    private fun changes(after: Long) = AccountChangesResponse(
        version = version,
        accounts = accounts.values.toList(),
        cards = cards.values.toList(),
        transactions = lines.values.filter { it.version > after }.sortedBy { it.version },
        hasMore = false,
    )

    private fun openAccount(id: String, request: OpenAccountRequest): DemoAnswer {
        if (id in accounts) return DemoAnswer.done
        if (findOpenIn(request.currency) != null) return conflict(AccountsApiErrorCodes.CURRENCY_TAKEN)
        val iban = Iban.of("UA", PLAZA_BANK + digits(ACCOUNT_DIGITS)).value
        accounts[id] = AccountResponse(id, AccountKinds.CURRENT, request.name.trim(), iban, request.currency, 0)
        return changed()
    }

    private fun closeAccount(id: String): DemoAnswer {
        val account = accounts[id] ?: return DemoAnswer.notFound
        if (account.closedAt != null) return DemoAnswer.done
        val isWaiting = lines.values.any { it.accountId == id && it.status == TransactionStatuses.PENDING }
        if (isWaiting) return conflict(AccountsApiErrorCodes.PAYMENT_PENDING)
        if (account.balanceMinor != 0L) return conflict(AccountsApiErrorCodes.NOT_EMPTY)
        accounts[id] = account.copy(closedAt = clock.now().toEpochMilliseconds())
        onCardsClosed(cards.values.filter { it.accountId == id }.map { it.id }.toSet())
        return changed()
    }

    private fun issueCard(id: String, request: IssueCardRequest): DemoAnswer {
        if (id in cards) return DemoAnswer.done
        if (findOpen(request.accountId) == null) return DemoAnswer.notFound
        // The story's cards never go away, so there is always one to copy the person and the date from.
        val other = cards.values.first()
        cards[id] = CardResponse(
            id = id,
            accountId = request.accountId,
            network = request.network,
            number = plazaCard(request.network, digits(CARD_DIGITS)),
            expiryMonth = other.expiryMonth,
            expiryYear = other.expiryYear,
            cvv = digits(CVV_DIGITS),
            holder = other.holder,
            isFrozen = false,
            name = request.name,
        )
        return changed()
    }

    private fun freeze(id: String, isFrozen: Boolean): DemoAnswer {
        val card = findCard(id) ?: return DemoAnswer.notFound
        cards[id] = card.with(isFrozen = isFrozen)
        return changed()
    }

    private fun closeCard(id: String): DemoAnswer {
        val card = cards[id] ?: return DemoAnswer.notFound
        if (card.closedAt != null) return DemoAnswer.done
        cards[id] = card.with(closedAt = clock.now().toEpochMilliseconds())
        onCardsClosed(setOf(id))
        return changed()
    }

    /** Every change has a version, also one without a line. */
    private fun changed(): DemoAnswer {
        version++
        tellTheApp()
        return DemoAnswer.done
    }

    private fun tellTheApp() = happen { step { AccountsSignal.CHANGED } }

    private fun save(line: TransactionResponse) {
        lines[line.id] = line.copy(version = ++version)
        val account = accounts.getValue(line.accountId)
        accounts[account.id] = account.copy(balanceMinor = account.balanceMinor + line.amountMinor)
    }

    private companion object {
        /** Of `/v1/accounts/{resource}` and `/v1/accounts/cards/{id}`. */
        const val RESOURCE = 2
        const val CARD = 3
        const val ACCOUNT_DIGITS = 19
        const val CARD_DIGITS = 9
        const val CVV_DIGITS = 3
    }
}

private fun CardResponse.with(isFrozen: Boolean = this.isFrozen, closedAt: Long? = this.closedAt) = CardResponse(
    id = id,
    accountId = accountId,
    network = network,
    number = number,
    expiryMonth = expiryMonth,
    expiryYear = expiryYear,
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
    name = name,
    closedAt = closedAt,
)

/** What a line of the ledger knows of its payment. */
internal class DemoLinePayment(val id: String, val status: String, val purpose: String? = null)

private fun digits(count: Int) = buildString { repeat(count) { append(Random.nextInt(10)) } }

/** The same numbers as on the server: not a real bank's code, and cards that start like their network's. */
internal const val PLAZA_BANK = "999999"
internal val PLAZA_CARDS = mapOf("visa" to "400099", "mastercard" to "555599")

/** @param number the digits between the bank's own and the check digit. */
internal fun plazaCard(network: String, number: String): String =
    CardNumber.of(PLAZA_CARDS.getValue(network) + number).digits
