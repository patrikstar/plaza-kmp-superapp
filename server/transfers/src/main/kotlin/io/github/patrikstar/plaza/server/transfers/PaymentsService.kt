package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.EntryPayment
import io.github.patrikstar.plaza.server.common.EntryStatus
import io.github.patrikstar.plaza.server.common.HeldPayment
import io.github.patrikstar.plaza.server.common.HeldPaymentListener
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.Mail
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.SecretHasher
import io.github.patrikstar.plaza.server.common.User
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.refused
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.shared.kernel.Money
import java.math.BigDecimal
import java.time.Clock
import java.util.UUID
import java.util.random.RandomGenerator

/**
 * Money to somebody else (ADR-030, ADR-036, ADR-047): to an account by its number, or to a user of Plaza. Everyone whose
 * money moves is locked until the move is written, so two payments at once can't spend the same money.
 */
@Suppress("LongParameterList") // What payments stand on.
internal class PaymentsService(
    private val store: TransfersStore,
    private val changes: TransferChanges,
    private val ledger: Ledger,
    private val users: UserDirectory,
    private val holds: HeldPaymentListener,
    private val mailer: Mailer,
    private val hasher: SecretHasher,
    private val clock: Clock,
    private val random: RandomGenerator,
) {
    /** Checks the payment first, so nobody gets a code for one that can't be sent. */
    suspend fun requestCode(userId: UUID, paymentId: String, request: PaymentRequest): PaymentCodeResponse {
        val id = uuid(paymentId)
        val payment = named(request.validated())
        val email = requireUser(userId).email
        val code = buildString { repeat(TransferRules.CODE_LENGTH) { append(random.nextInt(10)) } }
        var amount: Money? = null
        changes.change(setOf(userId)) {
            if (records.findPayment(id) != null) throw idempotencyConflict()
            if (records.findCode(id)?.let { it.userId != userId } == true) throw idempotencyConflict()
            val from = requireAccount(payment.fromAccountId, userId)
            requireRecipient(payment, from)
            requireOpenRequest(payment, from, userId)
            if (ledger.balance(from) < payment.amountMinor) throw insufficientFunds()
            if (payment.heldPayment(id, from)?.let(holds::accepts) == false) throw holdRefused()
            records.putCode(
                PaymentCodeRecord(
                    paymentId = id,
                    userId = userId,
                    accountId = from.id,
                    recipientValue = payment.recipient.value,
                    amountMinor = payment.amountMinor,
                    codeHash = hasher.hash(code),
                    expiresAt = clock.millis() + TransferRules.CODE_LIFETIME.inWholeMilliseconds,
                    failedAttempts = 0,
                ),
            )
            amount = Money(payment.amountMinor, from.currency)
        }
        amount?.let { mailer.send(codeMail(email, code, payment.recipientName, it)) }
        return PaymentCodeResponse(TransferRules.CODE_LENGTH, TransferRules.CODE_LIFETIME.inWholeSeconds)
    }

    /**
     * To an account of Plaza the money arrives at once. Another bank answers later ([settleDue]); until then the payment
     * is pending, and the money has already left. So is one that is held for a purchase, until [HeldPayments.end].
     */
    suspend fun pay(userId: UUID, paymentId: String, request: PaymentRequest) {
        val id = uuid(paymentId)
        val payment = named(request.validated())
        val sender = requireUser(userId)
        // Found before the lock: an account never changes hands, and both people are locked at once.
        val recipientId = payment.recipient.personId ?: store.transaction { findByNumber(payment.recipient)?.userId }
        var codeProblem: ApiException? = null
        var held: HeldPayment? = null
        changes.change(setOfNotNull(userId, recipientId)) {
            records.findPayment(id)?.let { existing ->
                if (!existing.isFor(payment, userId)) throw idempotencyConflict()
                return@change
            }
            val from = requireAccount(payment.fromAccountId, userId)
            val to = requireRecipient(payment, from)
            val moneyRequest = requireOpenRequest(payment, from, userId)
            if (ledger.balance(from) < payment.amountMinor) throw insufficientFunds()
            codeProblem = codeProblem(id, userId, payment, from)
            // Not thrown here: that would forget the failed attempt.
            if (codeProblem != null) return@change

            records.deleteCode(id)
            val hold = payment.heldPayment(id, from)
            held = hold
            // Somebody in Plaza has the money at once, unless it is held.
            val arrivesAt = to.takeIf { hold == null }
            val sent = payment.toRecord(id, from, isSettled = arrivesAt != null, version = nextVersion(userId))
            send(sent, from, arrivesAt, sender)
            if (payment.saveRecipient) {
                val recipient = RecipientRecord(payment.recipient, payment.recipientName, clock.millis())
                records.putRecipient(userId, recipient)
            }
            when {
                hold != null -> if (!holds.onHeld(hold)) throw holdRefused()
                moneyRequest != null -> closeRequest(moneyRequest, PersonTransferStatuses.COMPLETED)
                to != null && payment.recipient.personId != null -> addSent(id, from, to, payment.amountMinor)
            }
        }
        codeProblem?.let { throw it }
        held?.let(holds::announce)
    }

    /** Lets the other banks answer the payments whose time has come. */
    suspend fun settleDue() {
        val due = store.transaction { duePayments(clock.millis()) }
        for (payment in due) {
            changes.change(setOf(payment.userId)) {
                // Another server may have been faster.
                val pending = records.findPayment(payment.id)?.takeIf { it.status == PaymentStatuses.PENDING }
                    ?: return@change
                if (pending.recipient.isClosedInSandbox) {
                    val from = requireAccount(pending.accountId, pending.userId)
                    reject(pending, PaymentResponse.REJECTION_ACCOUNT_CLOSED, from, clock.millis())
                } else {
                    complete(pending, clock.millis())
                }
            }
        }
    }

    /** Writes the payment and moves its money. */
    private fun TransferChange.send(sent: PaymentRecord, from: LedgerAccount, to: LedgerAccount?, sender: User) {
        records.addPayment(sent)
        val status = if (to != null) EntryStatus.Completed else EntryStatus.Pending
        ledger.add(
            from,
            LedgerEntry(
                amountMinor = -sent.amount.amountMinor,
                kind = EntryKind.PaymentOut,
                title = sent.recipientName,
                payment = EntryPayment(sent.id, status, sent.purpose),
            ),
        )
        if (to != null) ledger.add(to, LedgerEntry(sent.amount.amountMinor, EntryKind.PaymentIn, sender.name))
    }

    /** The money sent to a user, as both of them see it. */
    private fun TransferChange.addSent(id: UUID, from: LedgerAccount, to: LedgerAccount, amountMinor: Long) {
        val isAdded = records.addShared(
            SharedTransferRecord(
                id = id,
                kind = PersonTransferKinds.SENT,
                payerId = from.userId,
                receiverId = to.userId,
                amount = Money(amountMinor, from.currency),
                status = PersonTransferStatuses.COMPLETED,
                createdAt = clock.millis(),
                payerVersion = nextVersion(from.userId),
                receiverVersion = nextVersion(to.userId),
            ),
        )
        // A request has this id.
        if (!isAdded) throw idempotencyConflict()
        addEvent(TransferEvent(id, authorId = from.userId, otherId = to.userId, createdAt = clock.millis()))
    }

    private suspend fun requireUser(id: UUID): User = users.find(listOf(id))[id] ?: throw personNotFound()

    /** A person is called what their account says, not what the app has sent. */
    private suspend fun named(payment: ValidPayment): ValidPayment {
        val personId = payment.recipient.personId ?: return payment
        return payment.copy(recipientName = requireUser(personId).name)
    }

    /** A closed one is as good as none: nothing can move there or be paid from it. So are savings. */
    private fun requireAccount(id: UUID, userId: UUID): LedgerAccount =
        ledger.find(id)?.takeIf { it.isOpen && it.isCurrent && it.userId == userId } ?: throw accountNotFound()

    private fun findByNumber(recipient: RecipientNumber): LedgerAccount? = when (recipient.kind) {
        RecipientAccountDto.KIND_IBAN -> ledger.findByIban(recipient.value)
        else -> ledger.findByCard(recipient.value)
    }

    /** The account in Plaza that gets the money; `null` for one in another bank. */
    private fun requireRecipient(payment: ValidPayment, from: LedgerAccount): LedgerAccount? {
        payment.recipient.personId?.let { personId ->
            if (personId == from.userId) throw sameAccount()
            return ledger.openAccounts(personId).firstOrNull { it.currency == from.currency }
                ?: throw recipientCurrency(from.currency)
        }
        val to = findByNumber(payment.recipient)
        if (to == null && payment.recipient.isPlaza) throw recipientNotFound()
        if (to?.id == from.id) throw sameAccount()
        val isTaken = if (to != null) to.currency == from.currency else payment.recipient.takes(from.currency)
        if (!isTaken) throw recipientCurrency(from.currency)
        return to
    }

    /** The request [payment] answers, if it names one: exactly what was asked, by whom it was asked. */
    private fun TransferChange.requireOpenRequest(
        payment: ValidPayment,
        from: LedgerAccount,
        userId: UUID,
    ): SharedTransferRecord? {
        val requestId = payment.requestId ?: return null
        val request = records.findShared(requestId)?.takeIf {
            it.kind == PersonTransferKinds.REQUEST && it.payerId == userId &&
                it.receiverId == payment.recipient.personId &&
                it.amount == Money(payment.amountMinor, from.currency)
        } ?: throw requestNotFound()
        if (request.status != PersonTransferStatuses.OPEN) throw requestClosed()
        return request
    }

    /** `null` when the payment may go; a wrong code is counted. */
    private fun TransferChange.codeProblem(
        id: UUID,
        userId: UUID,
        payment: ValidPayment,
        from: LedgerAccount,
    ): ApiException? {
        if (!TransferRules.needsCode(Money(payment.amountMinor, from.currency))) return null
        val typed = payment.code ?: return refused(TransfersApiErrorCodes.CODE_REQUIRED, "This amount needs a code")
        val issued = records.findCode(id)?.takeIf { it.isFor(payment, userId) && it.expiresAt > clock.millis() }
            ?: return codeExpired()
        if (hasher.matches(typed, issued.codeHash)) return null
        val failed = issued.failedAttempts + 1
        if (failed >= TransferRules.MAX_FAILED_CODES) {
            records.deleteCode(id)
            return codeExpired()
        }
        records.putCode(issued.copy(failedAttempts = failed))
        return refused(TransfersApiErrorCodes.CODE_INVALID, "Wrong code")
    }

    private fun ValidPayment.toRecord(id: UUID, from: LedgerAccount, isSettled: Boolean, version: Long): PaymentRecord {
        val now = clock.millis()
        return PaymentRecord(
            id = id,
            userId = from.userId,
            accountId = from.id,
            recipientName = recipientName,
            recipient = recipient,
            amount = Money(amountMinor, from.currency),
            status = if (isSettled) PaymentStatuses.COMPLETED else PaymentStatuses.PENDING,
            rejection = null,
            purpose = purpose,
            reference = reference,
            requestId = requestId,
            heldFor = heldFor,
            heldTerms = heldTerms,
            sentAt = now,
            settlesAt = when {
                heldFor != null -> null
                isSettled -> now
                else -> now + TransferRules.SETTLEMENT_TIME.inWholeMilliseconds
            },
            settledAt = now.takeIf { isSettled },
            version = version,
        )
    }
}

private fun PaymentRecord.isFor(payment: ValidPayment, userId: UUID): Boolean = this.userId == userId &&
    accountId == payment.fromAccountId && recipient == payment.recipient &&
    amount.amountMinor == payment.amountMinor && requestId == payment.requestId && heldFor == payment.heldFor &&
    heldTerms == payment.heldTerms

/** `null` when it goes straight to the recipient. */
private fun ValidPayment.heldPayment(id: UUID, from: LedgerAccount): HeldPayment? {
    val receiverId = recipient.personId ?: return null
    return heldFor?.let { HeldPayment(id, from.userId, receiverId, Money(amountMinor, from.currency), it, heldTerms) }
}

private fun PaymentCodeRecord.isFor(payment: ValidPayment, userId: UUID): Boolean = this.userId == userId &&
    accountId == payment.fromAccountId && recipientValue == payment.recipient.value &&
    amountMinor == payment.amountMinor

private fun codeMail(email: String, code: String, recipientName: String, amount: Money): Mail {
    val decimal = BigDecimal.valueOf(amount.amountMinor, amount.currency.fractionDigits).toPlainString()
    return Mail(
        to = email,
        subject = "$code is your Plaza code",
        text = """
            Your code to send $decimal ${amount.currency} to $recipientName: $code

            It works for ${TransferRules.CODE_LIFETIME.inWholeMinutes} minutes, and only for this payment. If this wasn't you, change your password.
        """.trimIndent(),
    )
}
