package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.banking.contract.AccountKinds
import io.github.patrikstar.plaza.feature.banking.contract.AccountResponse
import io.github.patrikstar.plaza.feature.banking.contract.BankingApiErrorCodes
import io.github.patrikstar.plaza.feature.banking.contract.BankingSignal
import io.github.patrikstar.plaza.feature.banking.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.banking.contract.CardResponse
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.banking.contract.RateResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.banking.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.banking.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone

/**
 * The bank's rules as in `server/banking`, for one customer (ADR-036). Two things are easier here: no payment asks for a
 * code, because there is no mailbox to send it to, and the rates stay as they are.
 */
internal class DemoBank(private val clock: Clock, timeZone: TimeZone, private val happen: Happen) {
    private val accounts = LinkedHashMap<String, AccountResponse>()
    private val cards = LinkedHashMap<String, CardResponse>()
    private val recipients = LinkedHashMap<RecipientAccountDto, RecipientResponse>()
    private val lines = LinkedHashMap<String, TransactionResponse>()

    /** Ids of transfers and payments that were made: sent again, they change nothing. */
    private val done = mutableSetOf<String>()
    private var version = 0L

    init {
        val story = DemoBankStory(clock.now(), timeZone)
        story.accounts.forEach { accounts[it.id] = it }
        story.cards.forEach { cards[it.id] = it }
        story.recipients.forEach { recipients[it.account] = it }
        story.lines.sortedBy { it.occurredAt }.forEach { add(it) }
    }

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(ID).orEmpty()
        return when (request.path.getOrNull(RESOURCE)) {
            "changes" -> DemoAnswer.ok(ChangesResponse.serializer(), changes(request.query["after"]?.toLong() ?: 0))
            "rate" -> rate(request.query["from"].orEmpty(), request.query["to"].orEmpty())
            "accounts" -> if (request.path.getOrNull(ID + 1) == "closed") {
                closeAccount(id)
            } else {
                openAccount(id, request.read(OpenAccountRequest.serializer()))
            }
            "cards" -> if (request.path.getOrNull(ID + 1) == "frozen") {
                freeze(id, request.read(CardFrozenRequest.serializer()).isFrozen)
            } else {
                issueCard(id, request.read(IssueCardRequest.serializer()))
            }
            "transfers" -> transfer(id, request.read(TransferRequest.serializer()))
            "payments" -> if (request.method == HttpMethod.Put) {
                pay(id, request.read(PaymentRequest.serializer()))
            } else {
                DemoAnswer.notFound
            }
            else -> DemoAnswer.notFound
        }
    }

    private fun changes(after: Long) = ChangesResponse(
        version = version,
        accounts = accounts.values.toList(),
        cards = cards.values.toList(),
        recipients = recipients.values.sortedByDescending { it.lastUsedAt },
        transactions = lines.values.filter { it.version > after }.sortedBy { it.version },
        hasMore = false,
    )

    private fun rate(from: String, to: String): DemoAnswer {
        val rate = DEMO_RATES[from to to] ?: return DemoAnswer.notFound
        return DemoAnswer.ok(RateResponse.serializer(), RateResponse(rate))
    }

    private fun openAccount(id: String, request: OpenAccountRequest): DemoAnswer {
        if (id in accounts) return DemoAnswer.done
        if (accounts.values.any { it.closedAt == null && it.currency == request.currency }) {
            return DemoAnswer.problem(HttpStatusCode.Conflict, BankingApiErrorCodes.CURRENCY_TAKEN)
        }
        val iban = Iban.of("UA", PLAZA_BANK + digits(ACCOUNT_DIGITS)).value
        accounts[id] = AccountResponse(id, AccountKinds.CURRENT, request.name.trim(), iban, request.currency, 0)
        return changed()
    }

    private fun closeAccount(id: String): DemoAnswer {
        val account = accounts[id] ?: return DemoAnswer.notFound
        if (account.closedAt != null) return DemoAnswer.done
        val isWaiting = lines.values.any { it.accountId == id && it.payment?.status == PaymentStatuses.PENDING }
        if (isWaiting) return DemoAnswer.problem(HttpStatusCode.Conflict, BankingApiErrorCodes.PAYMENT_PENDING)
        if (account.balanceMinor != 0L) {
            return DemoAnswer.problem(HttpStatusCode.Conflict, BankingApiErrorCodes.NOT_EMPTY)
        }
        accounts[id] = account.copy(closedAt = clock.now().toEpochMilliseconds())
        return changed()
    }

    private fun openAccountOf(id: String): AccountResponse? = accounts[id]?.takeIf { it.closedAt == null }

    private fun issueCard(id: String, request: IssueCardRequest): DemoAnswer {
        if (id in cards) return DemoAnswer.done
        if (openAccountOf(request.accountId) == null) return DemoAnswer.notFound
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
        val card = cards[id] ?: return DemoAnswer.notFound
        cards[id] = CardResponse(
            card.id,
            card.accountId,
            card.network,
            card.number,
            card.expiryMonth,
            card.expiryYear,
            card.cvv,
            card.holder,
            isFrozen,
            card.name,
        )
        return changed()
    }

    private fun transfer(id: String, request: TransferRequest): DemoAnswer {
        if (id in done) return DemoAnswer.done
        val from = openAccountOf(request.fromAccountId) ?: return DemoAnswer.notFound
        val to = openAccountOf(request.toAccountId) ?: return DemoAnswer.notFound
        if (from.id == to.id) return refused(BankingApiErrorCodes.SAME_ACCOUNT)
        if (from.balanceMinor < request.amountMinor) return insufficientFunds()
        val debit = Money(request.amountMinor, from.toCurrency())
        val credit = if (from.currency == to.currency) {
            debit
        } else {
            val rate = ExchangeRate.parse(
                from.toCurrency(),
                to.toCurrency(),
                DEMO_RATES.getValue(from.currency to to.currency),
            )
            if (rate.toPlainString() != request.rate) {
                return DemoAnswer.problem(HttpStatusCode.Conflict, BankingApiErrorCodes.RATE_CHANGED)
            }
            rate.convert(debit)
        }
        if (!credit.isPositive) return refused(BankingApiErrorCodes.AMOUNT_TOO_SMALL)
        done += id
        add(line(from, -debit.amountMinor, TransactionKinds.TRANSFER_OUT, to.name))
        add(line(to, credit.amountMinor, TransactionKinds.TRANSFER_IN, from.name))
        return changed()
    }

    private fun pay(id: String, request: PaymentRequest): DemoAnswer {
        if (id in done) return DemoAnswer.done
        val from = openAccountOf(request.fromAccountId) ?: return DemoAnswer.notFound
        val recipient = request.recipient
        // Nobody else has an account in this bank.
        if (recipient.isPlaza) return refused(BankingApiErrorCodes.RECIPIENT_NOT_FOUND)
        if (!recipient.takes(from.toCurrency())) return refused(BankingApiErrorCodes.RECIPIENT_CURRENCY)
        if (from.balanceMinor < request.amountMinor) return insufficientFunds()
        done += id
        val now = clock.now().toEpochMilliseconds()
        val payment = PaymentResponse(
            id = id,
            recipientName = request.recipientName,
            recipient = recipient,
            amountMinor = request.amountMinor,
            status = PaymentStatuses.PENDING,
            purpose = request.purpose,
            reference = request.reference,
            sentAt = now,
        )
        val sent = line(from, -request.amountMinor, TransactionKinds.PAYMENT_OUT, request.recipientName, payment)
        add(sent)
        if (request.saveRecipient) recipients[recipient] = RecipientResponse(request.recipientName, recipient, now)
        happen {
            delay(SETTLEMENT_TIME)
            step {
                settle(sent.id)
                BankingSignal.CHANGED
            }
        }
        return changed()
    }

    /** As on the server: a number with four zeros at its end is of a closed account, and the money comes back. */
    private fun settle(lineId: String) {
        val line = lines.getValue(lineId)
        val pending = checkNotNull(line.payment)
        val isRejected = pending.recipient.value.endsWith("0000")
        val settled = pending.copy(
            status = if (isRejected) PaymentStatuses.REJECTED else PaymentStatuses.COMPLETED,
            rejection = PaymentResponse.REJECTION_ACCOUNT_CLOSED.takeIf { isRejected },
            settledAt = clock.now().toEpochMilliseconds(),
        )
        lines[lineId] = line.copy(payment = settled, version = ++version)
        if (isRejected) {
            val account = accounts.getValue(line.accountId)
            add(line(account, pending.amountMinor, TransactionKinds.REFUND, pending.recipientName, settled))
        }
    }

    /** Every change of the bank has a version, also one without a line. */
    private fun changed(): DemoAnswer {
        version++
        happen { step { BankingSignal.CHANGED } }
        return DemoAnswer.done
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun line(
        account: AccountResponse,
        amountMinor: Long,
        kind: String,
        title: String,
        payment: PaymentResponse? = null,
    ) = TransactionResponse(
        id = Uuid.random().toString(),
        accountId = account.id,
        amountMinor = amountMinor,
        kind = kind,
        title = title,
        occurredAt = clock.now().toEpochMilliseconds(),
        version = 0,
        payment = payment,
    )

    private fun add(line: TransactionResponse) {
        lines[line.id] = line.copy(version = ++version)
        val account = accounts.getValue(line.accountId)
        accounts[account.id] = account.copy(balanceMinor = account.balanceMinor + line.amountMinor)
    }

    private companion object {
        /** Of `/v1/banking/{resource}/{id}`. */
        const val RESOURCE = 2
        const val ID = 3

        /** As long as on the server. */
        val SETTLEMENT_TIME = 3.seconds
        const val ACCOUNT_DIGITS = 19
        const val CARD_DIGITS = 9
        const val CVV_DIGITS = 3
    }
}

private fun digits(count: Int) = buildString { repeat(count) { append(Random.nextInt(10)) } }

private fun refused(code: String) = DemoAnswer.problem(HttpStatusCode.UnprocessableEntity, code)

private fun insufficientFunds() =
    DemoAnswer.problem(HttpStatusCode.Conflict, BankingApiErrorCodes.INSUFFICIENT_FUNDS)

private fun AccountResponse.toCurrency() = Currency(currency, fractionDigits = 2)

private val RecipientAccountDto.isPlaza: Boolean
    get() = if (kind == RecipientAccountDto.KIND_IBAN) {
        value.startsWith(PLAZA_BANK, startIndex = IBAN_BANK_CODE)
    } else {
        PLAZA_CARDS.values.any(value::startsWith)
    }

/** A card takes any currency, an IBAN what its country's accounts hold. */
private fun RecipientAccountDto.takes(currency: Currency): Boolean =
    kind == RecipientAccountDto.KIND_CARD || Iban.parse(value)?.takes(currency) == true

/** The same numbers as on the server: not a real bank's code, and cards that start like their network's. */
internal const val PLAZA_BANK = "999999"
private val PLAZA_CARDS = mapOf("visa" to "400099", "mastercard" to "555599")

/** @param number the digits between the bank's own and the check digit. */
internal fun plazaCard(network: String, number: String): String =
    CardNumber.of(PLAZA_CARDS.getValue(network) + number).digits

/** After the country and the check digits. */
private const val IBAN_BANK_CODE = 4

/** What one of the first buys of the second. */
private val DEMO_RATES = mapOf(
    ("EUR" to "UAH") to "48.5",
    ("UAH" to "EUR") to "0.020619",
    ("USD" to "UAH") to "41.8",
    ("UAH" to "USD") to "0.023923",
    ("EUR" to "USD") to "1.1603",
    ("USD" to "EUR") to "0.86186",
)
