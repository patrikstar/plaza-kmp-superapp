package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RateResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersSignal
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Everything that moves money, as in `server/transfers`, for one customer and the people of the demo's chats (ADR-047).
 * Two things are easier here: no payment asks for a code, because there is no mailbox to send it to, and the rates stay as
 * they are.
 *
 * @param showInChat a new transfer between me and a person gets its message.
 * @param buy begins a purchase with a payment to hold; `false` if that can't be bought.
 */
internal class DemoTransfers(
    private val clock: Clock,
    private val accounts: DemoAccounts,
    private val happen: Happen,
    private val showInChat: (PersonTransferResponse) -> Unit,
    private val buy: (paymentId: String, request: PaymentRequest, currency: String) -> Boolean,
) {
    private val payments = LinkedHashMap<String, Changed<PaymentResponse>>()
    private val personTransfers = LinkedHashMap<String, Changed<PersonTransferResponse>>()
    private val recipients = LinkedHashMap<RecipientAccountDto, RecipientResponse>()

    /** Ids of transfers between my accounts: sent again, they change nothing. */
    private val ownTransfers = mutableSetOf<String>()
    private var version = 0L

    init {
        demoRecipients(clock.now()).forEach { recipients[it.account] = it }
        (demoPayments(clock.now()) + demoOrderPayments(clock.now())).forEach { save(it) }
        demoPersonTransfers.forEach { save(it) }
    }

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(ID).orEmpty()
        return when (request.path.getOrNull(RESOURCE)) {
            "changes" ->
                DemoAnswer.ok(TransferChangesResponse.serializer(), changes(request.query["after"]?.toLong() ?: 0))
            "rate" -> rate(request.query["from"].orEmpty(), request.query["to"].orEmpty())
            "own" -> transfer(id, request.read(OwnTransferRequest.serializer()))
            "people" -> demoPeople.firstOrNull { it.id == id }
                ?.let { DemoAnswer.ok(PersonResponse.serializer(), PersonResponse(it.currencies)) }
                ?: DemoAnswer.notFound
            "payments" -> if (request.method == HttpMethod.Put) {
                pay(id, request.read(PaymentRequest.serializer()))
            } else {
                DemoAnswer.notFound
            }
            "requests" -> when (request.path.getOrNull(ID + 1)) {
                null -> ask(id, request.read(MoneyRequest.serializer()))
                "declined" -> close(id, PersonTransferStatuses.DECLINED) { it.payerId == DEMO_USER }
                "cancelled" -> close(id, PersonTransferStatuses.CANCELLED) { it.receiverId == DEMO_USER }
                else -> DemoAnswer.notFound
            }
            else -> DemoAnswer.notFound
        }
    }

    private fun changes(after: Long) = TransferChangesResponse(
        version = version,
        payments = payments.values.after(after),
        personTransfers = personTransfers.values.after(after),
        recipients = recipients.values.sortedByDescending { it.lastUsedAt },
        hasMore = false,
    )

    private fun rate(from: String, to: String): DemoAnswer {
        val rate = DEMO_RATES[from to to] ?: return DemoAnswer.notFound
        return DemoAnswer.ok(RateResponse.serializer(), RateResponse(rate))
    }

    private fun transfer(id: String, request: OwnTransferRequest): DemoAnswer {
        if (id in ownTransfers) return DemoAnswer.done
        val from = accounts.findOpen(request.fromAccountId) ?: return DemoAnswer.notFound
        val to = accounts.findOpen(request.toAccountId) ?: return DemoAnswer.notFound
        if (from.id == to.id) return refused(TransfersApiErrorCodes.SAME_ACCOUNT)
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
                return conflict(TransfersApiErrorCodes.RATE_CHANGED)
            }
            rate.convert(debit)
        }
        if (!credit.isPositive) return refused(TransfersApiErrorCodes.AMOUNT_TOO_SMALL)
        ownTransfers += id
        accounts.add(from.id, -debit.amountMinor, TransactionKinds.TRANSFER_OUT, to.name)
        accounts.add(to.id, credit.amountMinor, TransactionKinds.TRANSFER_IN, from.name)
        return DemoAnswer.done
    }

    private fun pay(id: String, request: PaymentRequest): DemoAnswer {
        if (id in payments) return DemoAnswer.done
        val from = accounts.findOpen(request.fromAccountId) ?: return DemoAnswer.notFound
        if (request.recipient.kind == RecipientAccountDto.KIND_PERSON) return payPerson(id, request, from)
        // Nobody else has an account number in this bank.
        if (request.recipient.isPlaza) return refused(TransfersApiErrorCodes.RECIPIENT_NOT_FOUND)
        if (!request.recipient.takes(from.toCurrency())) return refused(TransfersApiErrorCodes.RECIPIENT_CURRENCY)
        if (from.balanceMinor < request.amountMinor) return insufficientFunds()
        send(request.toPayment(id, from, request.recipientName, PaymentStatuses.PENDING))
        if (request.saveRecipient) {
            val now = clock.now().toEpochMilliseconds()
            recipients[request.recipient] = RecipientResponse(request.recipientName, request.recipient, now)
        }
        happen {
            delay(SETTLEMENT_TIME)
            step {
                settle(id)
                TransfersSignal.CHANGED
            }
        }
        return changed()
    }

    /** It arrives at once: the other one is in the same bank. Unless it is held for what they sell. */
    private fun payPerson(id: String, request: PaymentRequest, from: AccountResponse): DemoAnswer {
        val person = demoPeople.firstOrNull { it.id == request.recipient.value } ?: return DemoAnswer.notFound
        val asked = request.requestId?.let { requestId ->
            val asked = personTransfers[requestId]?.value?.takeIf {
                it.payerId == DEMO_USER && it.receiverId == person.id &&
                    it.amountMinor == request.amountMinor && it.currency == from.currency
            } ?: return DemoAnswer.notFound
            if (asked.status != PersonTransferStatuses.OPEN) return requestClosed()
            asked
        }
        if (from.currency !in person.currencies) return refused(TransfersApiErrorCodes.RECIPIENT_CURRENCY)
        if (from.balanceMinor < request.amountMinor) return insufficientFunds()
        if (request.heldFor != null) {
            if (!buy(id, request, from.currency)) return conflict(TransfersApiErrorCodes.HOLD_REFUSED)
            send(request.toPayment(id, from, person.name, PaymentStatuses.PENDING))
            return changed()
        }
        send(request.toPayment(id, from, person.name, PaymentStatuses.COMPLETED))
        if (asked != null) {
            save(asked.copy(status = PersonTransferStatuses.COMPLETED))
        } else {
            val sent = PersonTransferResponse(
                id = id,
                kind = PersonTransferKinds.SENT,
                payerId = DEMO_USER,
                receiverId = person.id,
                amountMinor = request.amountMinor,
                currency = from.currency,
                status = PersonTransferStatuses.COMPLETED,
            )
            save(sent)
            showInChat(sent)
        }
        return changed()
    }

    private fun ask(id: String, request: MoneyRequest): DemoAnswer {
        if (id in personTransfers) return DemoAnswer.done
        val person = demoPeople.firstOrNull { it.id == request.payerId } ?: return DemoAnswer.notFound
        if (accounts.findOpenIn(request.currency) == null) {
            return refused(TransfersApiErrorCodes.RECIPIENT_CURRENCY)
        }
        val asked = PersonTransferResponse(
            id = id,
            kind = PersonTransferKinds.REQUEST,
            payerId = person.id,
            receiverId = DEMO_USER,
            amountMinor = request.amountMinor,
            currency = request.currency,
            status = PersonTransferStatuses.OPEN,
        )
        save(asked)
        showInChat(asked)
        if (request.currency in person.currencies) {
            happen {
                delay(PAYING_TIME)
                step {
                    payMe(id, person)
                    TransfersSignal.CHANGED
                }
            }
        }
        return changed()
    }

    /** People of the demo pay what I ask for, unless I took it back meanwhile. */
    private fun payMe(id: String, person: DemoPerson) {
        val asked = personTransfers.getValue(id).value
        val account = accounts.findOpenIn(asked.currency) ?: return
        if (asked.status != PersonTransferStatuses.OPEN) return
        accounts.add(account.id, asked.amountMinor, TransactionKinds.PAYMENT_IN, person.name)
        save(asked.copy(status = PersonTransferStatuses.COMPLETED))
    }

    private fun close(id: String, status: String, isAllowed: (PersonTransferResponse) -> Boolean): DemoAnswer {
        val asked = personTransfers[id]?.value
            ?.takeIf { it.kind == PersonTransferKinds.REQUEST && isAllowed(it) }
            ?: return DemoAnswer.notFound
        return when (asked.status) {
            PersonTransferStatuses.OPEN -> {
                save(asked.copy(status = status))
                changed()
            }
            status -> DemoAnswer.done
            else -> requestClosed()
        }
    }

    private fun send(payment: PaymentResponse) {
        save(payment)
        accounts.add(
            payment.accountId,
            -payment.amountMinor,
            TransactionKinds.PAYMENT_OUT,
            payment.recipientName,
            DemoLinePayment(payment.id, payment.status, payment.purpose),
        )
    }

    /** As on the server: a number with four zeros at its end is of a closed account, and the money comes back. */
    private fun settle(id: String) {
        val isClosed = payments.getValue(id).value.recipient.value.endsWith("0000")
        end(id, rejection = PaymentResponse.REJECTION_ACCOUNT_CLOSED.takeIf { isClosed })
    }

    /** The purchase is over: the seller gets the money, or I get it back. */
    fun endHold(id: String, isReleased: Boolean) {
        end(id, rejection = PaymentResponse.REJECTION_RETURNED.takeIf { !isReleased })
        happen { step { TransfersSignal.CHANGED } }
    }

    private fun end(id: String, rejection: String?) {
        val pending = payments.getValue(id).value
        val isRejected = rejection != null
        val status = if (isRejected) PaymentStatuses.REJECTED else PaymentStatuses.COMPLETED
        save(
            pending.copy(
                status = status,
                rejection = rejection,
                settledAt = clock.now().toEpochMilliseconds(),
            ),
        )
        accounts.settle(id, status)
        if (isRejected) {
            accounts.add(
                pending.accountId,
                pending.amountMinor,
                TransactionKinds.REFUND,
                pending.recipientName,
                DemoLinePayment(id, status, pending.purpose),
            )
        }
    }

    private fun PaymentRequest.toPayment(id: String, from: AccountResponse, name: String, status: String) =
        PaymentResponse(
            id = id,
            accountId = from.id,
            recipientName = name,
            recipient = recipient,
            amountMinor = amountMinor,
            currency = from.currency,
            status = status,
            purpose = purpose,
            reference = reference,
            sentAt = clock.now().toEpochMilliseconds(),
            settledAt = clock.now().toEpochMilliseconds().takeIf { status == PaymentStatuses.COMPLETED },
        )

    private fun save(payment: PaymentResponse) {
        payments[payment.id] = Changed(++version, payment)
    }

    private fun save(transfer: PersonTransferResponse) {
        personTransfers[transfer.id] = Changed(++version, transfer)
    }

    private fun changed(): DemoAnswer {
        happen { step { TransfersSignal.CHANGED } }
        return DemoAnswer.done
    }

    /** @property version when [value] last changed. */
    private class Changed<T>(val version: Long, val value: T)

    private fun <T> Collection<Changed<T>>.after(version: Long): List<T> =
        filter { it.version > version }.sortedBy { it.version }.map { it.value }

    private companion object {
        /** Of `/v1/transfers/{resource}/{id}`. */
        const val RESOURCE = 2
        const val ID = 3

        /** As long as on the server. */
        val SETTLEMENT_TIME = 3.seconds

        /** Long enough to take a request back. */
        val PAYING_TIME = 8.seconds
    }
}

private fun refused(code: String) = DemoAnswer.problem(HttpStatusCode.UnprocessableEntity, code)

private fun conflict(code: String) = DemoAnswer.problem(HttpStatusCode.Conflict, code)

private fun insufficientFunds() = conflict(TransfersApiErrorCodes.INSUFFICIENT_FUNDS)

private fun requestClosed() = conflict(TransfersApiErrorCodes.REQUEST_CLOSED)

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
