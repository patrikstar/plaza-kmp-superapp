package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.feature.banking.contract.AccountKinds
import io.github.patrikstar.plaza.feature.banking.contract.AccountResponse
import io.github.patrikstar.plaza.feature.banking.contract.BankingApiErrorCodes
import io.github.patrikstar.plaza.feature.banking.contract.BankingSignal
import io.github.patrikstar.plaza.feature.banking.contract.CardResponse
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.banking.contract.RateResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.banking.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.banking.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransferRequest
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.Mail
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.SecretHasher
import io.github.patrikstar.plaza.server.common.User
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import io.ktor.http.HttpStatusCode
import java.math.BigDecimal
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import java.util.random.RandomGenerator

/**
 * The bank (ADR-036). Whoever's money moves is locked until the move is written, so two at once can't spend the same
 * money, and versions have no gaps.
 *
 * Every write can be repeated: an app that never got the answer sends it again.
 */
@Suppress("LongParameterList") // What the bank stands on.
internal class BankingService(
    private val store: BankingStore,
    private val users: UserDirectory,
    private val identities: VerifiedIdentities,
    private val rates: ExchangeRates,
    private val mailer: Mailer,
    private val hasher: SecretHasher,
    private val live: LiveConnections,
    private val clock: Clock,
    private val random: RandomGenerator,
) {
    private val numbers = PlazaNumbers(random)

    suspend fun changes(userId: UUID, after: Long): ChangesResponse = store.transaction {
        // First: a change made in between is then sent again next time, not skipped.
        val version = version(userId)
        val found = linesAfter(userId, after, limit = PAGE_SIZE + 1)
        val lines = found.take(PAGE_SIZE)
        val payments = payments(lines.mapNotNull { it.paymentId })
        val accounts = accounts(userId)
        val accountIds = accounts.map { it.id }
        val balances = balances(accountIds)
        val cards = cards(accountIds).groupBy { it.accountId }
        ChangesResponse(
            version = version,
            accounts = accounts.map { it.toResponse(balances[it.id] ?: 0) },
            cards = accounts.flatMap { cards[it.id].orEmpty() }.map { it.toResponse() },
            recipients = recipients(userId).map { RecipientResponse(it.name, it.number.toDto(), it.lastUsedAt) },
            transactions = lines.map { it.toResponse(payments[it.paymentId]) },
            hasMore = found.size > PAGE_SIZE,
        )
    }

    suspend fun rate(from: String, to: String): RateResponse =
        RateResponse(rates.rate(requireCurrency("from", from), requireCurrency("to", to)).toPlainString())

    /** One open in each currency (ADR-038), for someone the bank knows (ADR-037). */
    suspend fun openAccount(userId: UUID, accountId: String, request: OpenAccountRequest) {
        val id = uuid(accountId)
        val account = request.validated()
        if (identities.nameOf(userId) == null) throw identityRequired()
        change {
            addCustomer(userId)
            val customer = lock(userId)
            val mine = accounts(userId)
            mine.firstOrNull { it.id == id }?.let { existing ->
                if (existing.currency != account.currency) throw idempotencyConflict()
                return@change listOf(customer)
            }
            if (mine.any { it.isOpen && it.currency == account.currency }) throw currencyTaken()
            openCurrentAccount(customer, id, account, isFirst = mine.isEmpty())
            listOf(customer)
        }
    }

    /**
     * For good, together with its cards. Their numbers are never given out again: money sent to an old one must not reach
     * someone else.
     */
    suspend fun closeAccount(userId: UUID, accountId: String) {
        val id = uuid(accountId)
        change {
            val customer = lock(userId)
            val account = requireOwnAccount(id, userId)
            if (account.isOpen) {
                if (hasPendingPayment(id)) {
                    throw conflict(BankingApiErrorCodes.PAYMENT_PENDING, "A payment is on its way")
                }
                if ((balances(listOf(id))[id] ?: 0) != 0L) {
                    throw conflict(BankingApiErrorCodes.NOT_EMPTY, "There is money on the account")
                }
                closeAccount(id, clock.millis())
                customer.nextVersion()
            }
            listOf(customer)
        }
    }

    /** See `FirstAccount`. Its owner names every later one. */
    suspend fun openFirstAccount(userId: UUID, id: UUID, currency: String) {
        val account = requireCurrency("currency", currency).let { ValidAccount(firstAccountName(it), it) }
        change {
            addCustomer(userId)
            val customer = lock(userId)
            if (accounts(userId).isEmpty()) openCurrentAccount(customer, id, account, isFirst = true)
            listOf(customer)
        }
    }

    /** As many for an account as its owner wants (ADR-041 Amendment 4). */
    suspend fun issueCard(userId: UUID, cardId: String, request: IssueCardRequest) {
        val id = uuid(cardId)
        val card = request.validated()
        val holderName = identities.nameOf(userId) ?: throw identityRequired()
        change {
            val customer = lock(userId)
            val account = requireOwnAccount(card.accountId, userId)
            val existing = findCard(id)
            if (existing != null) {
                if (!existing.isFor(card)) throw idempotencyConflict()
            } else {
                if (!account.isOpen) throw accountNotFound()
                if (!addCard(newCard(id, account, card, holderName))) throw idempotencyConflict()
                customer.nextVersion()
            }
            listOf(customer)
        }
    }

    suspend fun setCardFrozen(userId: UUID, cardId: String, isFrozen: Boolean) {
        val id = uuid(cardId)
        change {
            val customer = lock(userId)
            val card =
                findCard(id)?.takeIf { findAccount(it.accountId)?.isOpenOf(userId) == true }
                    ?: throw notFound("This card")
            if (card.isFrozen != isFrozen) {
                setCardFrozen(id, isFrozen)
                customer.nextVersion()
            }
            listOf(customer)
        }
    }

    suspend fun transfer(userId: UUID, transferId: String, request: TransferRequest) {
        val id = uuid(transferId)
        val fromId = uuid(request.fromAccountId)
        val toId = uuid(request.toAccountId)
        requireAmount(request.amountMinor)
        if (fromId == toId) throw refused(BankingApiErrorCodes.SAME_ACCOUNT, "Both ends are one account")

        val (from, to, isDone) = store.transaction {
            Triple(requireOwnAccount(fromId, userId), requireOwnAccount(toId, userId), findTransfer(id) != null)
        }
        // Asked outside the transaction: another server may be slow, and the lock would keep everything else waiting.
        val rate = if (from.currency == to.currency || isDone) null else rates.rate(from.currency, to.currency)

        change {
            val customer = lock(userId)
            findTransfer(id)?.let { existing ->
                val isSame = existing.fromAccountId == fromId && existing.toAccountId == toId &&
                    existing.debitMinor == request.amountMinor
                if (!isSame) throw idempotencyConflict()
                return@change listOf(customer)
            }
            // Closed in the meantime?
            if (!requireOwnAccount(fromId, userId).isOpen ||
                !requireOwnAccount(toId, userId).isOpen
            ) {
                throw accountNotFound()
            }
            // The user agreed to the amount they saw, not to whatever the rate is now.
            if (rate?.toPlainString() != request.rate) {
                throw conflict(BankingApiErrorCodes.RATE_CHANGED, "The rate is ${rate?.toPlainString()} now")
            }
            requireFunds(from, request.amountMinor)
            val debit = Money(request.amountMinor, from.currency)
            val credit = rate?.convert(debit) ?: debit
            if (!credit.isPositive) throw refused(BankingApiErrorCodes.AMOUNT_TOO_SMALL, "Nothing would arrive")
            addTransfer(
                TransferRecord(
                    id = id,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    debitMinor = debit.amountMinor,
                    creditMinor = credit.amountMinor,
                    rate = rate?.toPlainString(),
                    occurredAt = clock.millis(),
                ),
            )
            addLine(customer.line(from, -debit.amountMinor, TransactionKinds.TRANSFER_OUT, to.name))
            addLine(customer.line(to, credit.amountMinor, TransactionKinds.TRANSFER_IN, from.name))
            listOf(customer)
        }
    }

    /** Checks the payment first, so nobody gets a code for one that can't be sent. */
    suspend fun requestCode(userId: UUID, paymentId: String, request: PaymentRequest): PaymentCodeResponse {
        val id = uuid(paymentId)
        val payment = request.validated()
        val email = requireUser(userId).email
        val code = numbers.digits(BankRules.CODE_LENGTH)
        val currency = store.transaction {
            lock(userId)
            if (findPayment(id) != null) throw idempotencyConflict()
            if (findCode(id)?.let { it.userId != userId } == true) throw idempotencyConflict()
            val from = requireAccount(payment.fromAccountId, userId)
            requireRecipient(payment, from)
            requireFunds(from, payment.amountMinor)
            putCode(
                PaymentCodeRecord(
                    paymentId = id,
                    userId = userId,
                    accountId = from.id,
                    recipientValue = payment.recipient.value,
                    amountMinor = payment.amountMinor,
                    codeHash = hasher.hash(code),
                    expiresAt = clock.millis() + BankRules.CODE_LIFETIME.inWholeMilliseconds,
                    failedAttempts = 0,
                ),
            )
            from.currency
        }
        mailer.send(codeMail(email, code, payment, currency))
        return PaymentCodeResponse(BankRules.CODE_LENGTH, BankRules.CODE_LIFETIME.inWholeSeconds)
    }

    /**
     * To an account of Plaza the money arrives at once. Another bank answers later ([settleDue]); until then the payment
     * is pending, and the money has already left.
     */
    suspend fun pay(userId: UUID, paymentId: String, request: PaymentRequest) {
        val id = uuid(paymentId)
        val payment = request.validated()
        val sender = requireUser(userId)
        var codeProblem: ApiException? = null
        change {
            // The recipient is found before the lock: an account never changes hands, and both people are locked at once.
            val recipientId = findPlazaAccount(payment.recipient)?.userId
            val customers = lockCustomers(setOfNotNull(userId, recipientId))
            val customer = customers[userId] ?: throw accountNotFound()
            findPayment(id)?.let { existing ->
                if (!existing.isFor(payment, userId)) throw idempotencyConflict()
                return@change listOf(customer)
            }
            val from = requireAccount(payment.fromAccountId, userId)
            val to = requireRecipient(payment, from)
            requireFunds(from, payment.amountMinor)
            codeProblem = codeProblem(id, userId, payment, from.currency)
            // Not thrown here: that would forget the failed attempt.
            if (codeProblem != null) return@change listOf(customer)

            deleteCode(id)
            val sent = payment.toRecord(id, userId, isSettled = to != null)
            addPayment(sent)
            addLine(customer.line(from, -sent.amountMinor, TransactionKinds.PAYMENT_OUT, sent.recipientName, id))
            if (to != null) {
                val receiver = customers[to.userId] ?: throw recipientNotFound()
                addLine(receiver.line(to, sent.amountMinor, TransactionKinds.PAYMENT_IN, sender.name))
            }
            if (payment.saveRecipient) {
                putRecipient(userId, RecipientRecord(sent.recipient, sent.recipientName, sent.sentAt))
            }
            customers.values
        }
        codeProblem?.let { throw it }
    }

    /** Lets the other banks answer the payments whose time has come. */
    suspend fun settleDue() {
        val due = store.transaction { duePayments(clock.millis()) }
        for (payment in due) {
            change {
                val customer = lockCustomers(setOf(payment.userId))[payment.userId] ?: return@change emptyList()
                // Another server may have been faster.
                val pending = findPayment(payment.id)?.takeIf { it.status == PaymentStatuses.PENDING }
                    ?: return@change emptyList()
                val isRejected = pending.recipient.isClosedInSandbox
                val settled = pending.copy(
                    status = if (isRejected) PaymentStatuses.REJECTED else PaymentStatuses.COMPLETED,
                    rejection = PaymentResponse.REJECTION_ACCOUNT_CLOSED.takeIf { isRejected },
                    settledAt = clock.millis(),
                )
                settle(settled, lineVersion = customer.nextVersion())
                if (isRejected) {
                    val account = requireAccount(pending.accountId, pending.userId)
                    val refund = pending.amountMinor
                    addLine(customer.line(account, refund, TransactionKinds.REFUND, pending.recipientName, pending.id))
                }
                listOf(customer)
            }
        }
    }

    /** Runs [block] in a transaction and tells everyone it returns about the changes, if it made any. */
    private suspend fun change(block: BankingRecords.() -> Collection<Customer>) {
        val changed = store.transaction {
            block().filter { it.isChanged }.onEach(::saveVersion)
        }
        // After the transaction: whoever hears of the change must find it. Also to the user's other devices.
        changed.forEach { live.send(it.userId, BankingSignal.CHANGED) }
    }

    private suspend fun requireUser(id: UUID): User = users.find(listOf(id))[id] ?: throw notFound("This user")

    private fun BankingRecords.lock(userId: UUID): Customer =
        lockCustomers(setOf(userId))[userId] ?: throw accountNotFound()

    /** A closed one is as good as none: nothing can move there or be paid from it. */
    private fun BankingRecords.requireAccount(id: UUID, userId: UUID): AccountRecord =
        findAccount(id)?.takeIf { it.isOpenOf(userId) } ?: throw accountNotFound()

    /** Also a closed one: for what may have been done before it was closed, and is only repeated. */
    private fun BankingRecords.requireOwnAccount(id: UUID, userId: UUID): AccountRecord =
        findAccount(id)?.takeIf { it.userId == userId } ?: throw accountNotFound()

    private fun AccountRecord.isOpenOf(userId: UUID) = isOpen && this.userId == userId

    private fun BankingRecords.requireFunds(account: AccountRecord, amountMinor: Long) {
        if ((balances(listOf(account.id))[account.id] ?: 0) < amountMinor) {
            throw conflict(BankingApiErrorCodes.INSUFFICIENT_FUNDS, "The account holds less")
        }
    }

    private fun BankingRecords.findPlazaAccount(recipient: RecipientNumber): AccountRecord? = when {
        !recipient.isPlaza -> null
        recipient.kind == RecipientAccountDto.KIND_IBAN -> findAccountByIban(recipient.value)
        else -> findAccountByCard(recipient.value)
    }?.takeIf { it.isOpen }

    /** The account in Plaza that gets the money; `null` for one in another bank. */
    private fun BankingRecords.requireRecipient(payment: ValidPayment, from: AccountRecord): AccountRecord? {
        val to = findPlazaAccount(payment.recipient)
        if (to == null && payment.recipient.isPlaza) throw recipientNotFound()
        if (to?.id == from.id) throw refused(BankingApiErrorCodes.SAME_ACCOUNT, "Both ends are one account")
        val isTaken = if (to != null) to.currency == from.currency else payment.recipient.takes(from.currency)
        if (!isTaken) throw refused(BankingApiErrorCodes.RECIPIENT_CURRENCY, "It can't take ${from.currency}")
        return to
    }

    /** `null` when the payment may go; a wrong code is counted. */
    private fun BankingRecords.codeProblem(
        id: UUID,
        userId: UUID,
        payment: ValidPayment,
        currency: Currency,
    ): ApiException? {
        if (!BankRules.needsCode(Money(payment.amountMinor, currency))) return null
        val typed = payment.code ?: return refused(BankingApiErrorCodes.CODE_REQUIRED, "This amount needs a code")
        val issued = findCode(id)?.takeIf { it.isFor(payment, userId) && it.expiresAt > clock.millis() }
            ?: return codeExpired()
        if (hasher.matches(typed, issued.codeHash)) return null
        val failed = issued.failedAttempts + 1
        if (failed >= BankRules.MAX_FAILED_CODES) {
            deleteCode(id)
            return codeExpired()
        }
        putCode(issued.copy(failedAttempts = failed))
        return refused(BankingApiErrorCodes.CODE_INVALID, "Wrong code")
    }

    private fun BankingRecords.newIban(): String =
        generateSequence { numbers.iban() }.first { findAccountByIban(it) == null }

    private fun BankingRecords.openCurrentAccount(
        customer: Customer,
        id: UUID,
        account: ValidAccount,
        isFirst: Boolean,
    ) {
        val opened = AccountRecord(
            id = id,
            userId = customer.userId,
            kind = AccountKinds.CURRENT,
            name = account.name,
            iban = newIban(),
            currency = account.currency,
            openedAt = clock.millis(),
        )
        if (!addAccount(opened)) throw idempotencyConflict()
        if (isFirst) {
            val bonus = BankRules.welcomeBonus(account.currency).amountMinor
            addLine(customer.line(opened, bonus, TransactionKinds.WELCOME_BONUS, BANK_NAME))
        } else {
            customer.nextVersion()
        }
    }

    private fun BankingRecords.newCard(
        id: UUID,
        account: AccountRecord,
        card: ValidCard,
        holderName: String,
    ): CardRecord {
        val now = clock.instant()
        val expiry = now.atZone(ZoneOffset.UTC).plusYears(BankRules.CARD_YEARS)
        return CardRecord(
            id = id,
            accountId = account.id,
            network = card.network,
            number = generateSequence { numbers.card(card.network) }.first { findAccountByCard(it) == null },
            expiryMonth = expiry.monthValue,
            expiryYear = expiry.year,
            cvv = numbers.digits(CVV_LENGTH),
            holder = holderName.uppercase(),
            isFrozen = false,
            name = card.name,
            issuedAt = now.toEpochMilli(),
        )
    }

    private fun Customer.line(
        account: AccountRecord,
        amountMinor: Long,
        kind: String,
        title: String,
        paymentId: UUID? = null,
    ) = LedgerLine(
        id = UUID.randomUUID(),
        userId = userId,
        accountId = account.id,
        amountMinor = amountMinor,
        kind = kind,
        title = title,
        paymentId = paymentId,
        occurredAt = clock.millis(),
        version = nextVersion(),
    )

    private fun ValidPayment.toRecord(id: UUID, userId: UUID, isSettled: Boolean): PaymentRecord {
        val now = clock.millis()
        return PaymentRecord(
            id = id,
            userId = userId,
            accountId = fromAccountId,
            recipientName = recipientName,
            recipient = recipient,
            amountMinor = amountMinor,
            status = if (isSettled) PaymentStatuses.COMPLETED else PaymentStatuses.PENDING,
            rejection = null,
            purpose = purpose,
            reference = reference,
            sentAt = now,
            settlesAt = if (isSettled) now else now + BankRules.SETTLEMENT_TIME.inWholeMilliseconds,
            settledAt = now.takeIf { isSettled },
        )
    }

    private companion object {
        const val PAGE_SIZE = 200
        const val BANK_NAME = "Plaza Bank"
        const val CVV_LENGTH = 3
    }
}

private fun CardRecord.isFor(card: ValidCard): Boolean =
    accountId == card.accountId && network == card.network && name == card.name

private fun PaymentRecord.isFor(payment: ValidPayment, userId: UUID): Boolean = this.userId == userId &&
    accountId == payment.fromAccountId && recipient == payment.recipient && amountMinor == payment.amountMinor

private fun PaymentCodeRecord.isFor(payment: ValidPayment, userId: UUID): Boolean = this.userId == userId &&
    accountId == payment.fromAccountId && recipientValue == payment.recipient.value &&
    amountMinor == payment.amountMinor

private fun codeMail(email: String, code: String, payment: ValidPayment, currency: Currency): Mail {
    val amount = BigDecimal.valueOf(payment.amountMinor, currency.fractionDigits).toPlainString()
    return Mail(
        to = email,
        subject = "$code is your Plaza code",
        text = """
            Your code to send $amount $currency to ${payment.recipientName}: $code

            It works for ${BankRules.CODE_LIFETIME.inWholeMinutes} minutes, and only for this payment. If this wasn't you, change your password.
        """.trimIndent(),
    )
}

private fun RecipientNumber.toDto() = RecipientAccountDto(kind, value)

private fun AccountRecord.toResponse(balanceMinor: Long) =
    AccountResponse(id.toString(), kind, name, iban, currency.code, balanceMinor, closedAt)

private fun CardRecord.toResponse() = CardResponse(
    id = id.toString(),
    accountId = accountId.toString(),
    network = network,
    number = number,
    expiryMonth = expiryMonth,
    expiryYear = expiryYear,
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
    name = name,
)

private fun LedgerLine.toResponse(payment: PaymentRecord?) = TransactionResponse(
    id = id.toString(),
    accountId = accountId.toString(),
    amountMinor = amountMinor,
    kind = kind,
    title = title,
    occurredAt = occurredAt,
    version = version,
    payment = payment?.toResponse(),
)

private fun PaymentRecord.toResponse() = PaymentResponse(
    id = id.toString(),
    recipientName = recipientName,
    recipient = recipient.toDto(),
    amountMinor = amountMinor,
    status = status,
    rejection = rejection,
    purpose = purpose,
    reference = reference,
    sentAt = sentAt,
    settledAt = settledAt,
)

private fun conflict(code: String, title: String) = ApiException(HttpStatusCode.Conflict, code, title)

private fun refused(code: String, title: String) = ApiException(HttpStatusCode.UnprocessableEntity, code, title)

private fun accountNotFound() = notFound("This account")

private fun recipientNotFound() = refused(BankingApiErrorCodes.RECIPIENT_NOT_FOUND, "Nobody in Plaza has this account")

private fun codeExpired() = refused(BankingApiErrorCodes.CODE_EXPIRED, "The code is too old or spent")

private fun currencyTaken() =
    conflict(BankingApiErrorCodes.CURRENCY_TAKEN, "There is an account in this currency")

private fun identityRequired() = ApiException(
    HttpStatusCode.Forbidden,
    BankingApiErrorCodes.IDENTITY_REQUIRED,
    "The identity isn't confirmed",
)

private fun idempotencyConflict() =
    conflict(BankingApiErrorCodes.IDEMPOTENCY_CONFLICT, "This id was used for something else")

/** The usual account of a customer is in hryvnias (ADR-041). */
private fun firstAccountName(currency: Currency): String =
    if (currency == Currency.UAH) "Regular account" else "Currency account"
