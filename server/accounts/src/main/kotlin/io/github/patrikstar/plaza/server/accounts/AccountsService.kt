package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsRules
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRateResponse
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRatesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.BANK_NAME
import io.github.patrikstar.plaza.server.common.ClosedCardsListener
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import java.util.random.RandomGenerator

/**
 * Accounts and their cards (ADR-036, ADR-047). Whoever's accounts change is locked until the change is written, so
 * versions have no gaps; money moves the same way through [AccountsLedger].
 *
 * Every write can be repeated: an app that never got the answer sends it again.
 */
internal class AccountsService(
    private val store: AccountsStore,
    private val identities: VerifiedIdentities,
    private val unsettled: UnsettledMoney,
    private val loans: OpenLoans,
    private val closedCards: ClosedCardsListener,
    private val live: LiveConnections,
    private val clock: Clock,
    random: RandomGenerator,
) {
    private val numbers = PlazaNumbers(random)

    suspend fun changes(userId: UUID, after: Long): AccountChangesResponse = store.transaction {
        // First: a change made in between is then sent again next time, not skipped.
        val version = version(userId)
        val found = linesAfter(userId, after, limit = PAGE_SIZE + 1)
        val lines = found.take(PAGE_SIZE)
        val accounts = accounts(userId)
        val accountIds = accounts.map { it.id }
        val balances = balances(accountIds)
        val cards = cards(accountIds).groupBy { it.accountId }
        AccountChangesResponse(
            version = version,
            accounts = accounts.map { it.toResponse(balances[it.id] ?: 0) },
            cards = accounts.flatMap { cards[it.id].orEmpty() }.map { it.toResponse() },
            transactions = lines.map { it.toResponse() },
            hasMore = found.size > PAGE_SIZE,
        )
    }

    suspend fun savingsRates(): SavingsRatesResponse = store.transaction {
        val rates = savingsRates()
        // In the order of the rules: the table has none.
        SavingsRatesResponse(
            AccountsRules.CURRENCIES.mapNotNull { code ->
                rates[code]?.let { SavingsRateResponse(code, it) }
            },
        )
    }

    /** One of each kind open in each currency (ADR-038, ADR-055), for someone the bank knows (ADR-037). */
    suspend fun openAccount(userId: UUID, accountId: String, request: OpenAccountRequest) {
        val id = uuid(accountId)
        val account = request.validated()
        if (identities.nameOf(userId) == null) throw identityRequired()
        change {
            addCustomer(userId)
            val customer = lock(userId)
            val mine = accounts(userId)
            mine.firstOrNull { it.id == id }?.let { existing ->
                if (existing.currency != account.currency || existing.kind != account.kind) throw idempotencyConflict()
                return@change customer
            }
            val inCurrency = mine.filter { it.isOpen && it.currency == account.currency }
            if (inCurrency.any { it.kind == account.kind }) throw currencyTaken()
            if (account.kind == AccountKinds.SAVINGS) {
                if (inCurrency.none { it.isCurrent }) throw currentRequired()
                openAccount(customer, id, account, newSavingsTerms(account.currency))
                customer.nextVersion()
            } else {
                openCurrentAccount(customer, id, account, isFirst = mine.isEmpty())
            }
            customer
        }
    }

    /**
     * For good, together with its cards. Their numbers are never given out again: money sent to an old one must not reach
     * someone else.
     */
    suspend fun closeAccount(userId: UUID, accountId: String) {
        val id = uuid(accountId)
        changeWithClosedCards(userId) {
            val customer = lock(userId)
            val account = requireOwnAccount(id, userId)
            val closing = if (account.isOpen) cards(listOf(id)).filter { it.isOpen } else emptyList()
            if (account.isOpen && !account.isCurrent) {
                emptySavings(customer, account)
                closeAccount(id, clock.millis())
                customer.nextVersion()
            } else if (account.isOpen) {
                if (accounts(userId).any { it.isOpen && !it.isCurrent && it.currency == account.currency }) {
                    throw conflict(AccountsApiErrorCodes.SAVINGS_OPEN, "Savings in this currency are open")
                }
                if (account.currency in loans.currenciesOf(userId)) {
                    throw conflict(AccountsApiErrorCodes.LOAN_OPEN, "A loan is paid from this account")
                }
                // Also money that is held for them: it must have somewhere to go (ADR-050).
                if (hasPendingPayment(id) || account.currency in unsettled.currenciesOf(userId)) {
                    throw conflict(AccountsApiErrorCodes.PAYMENT_PENDING, "A payment is on its way")
                }
                if ((balances(listOf(id))[id] ?: 0) != 0L) {
                    throw conflict(AccountsApiErrorCodes.NOT_EMPTY, "There is money on the account")
                }
                closeAccount(id, clock.millis())
                customer.nextVersion()
            }
            Closing(customer, closing)
        }
    }

    /** See `FirstAccount`. Its owner names every later one. */
    suspend fun openFirstAccount(userId: UUID, id: UUID, currency: String) {
        val account = requireCurrency("currency", currency).let {
            ValidAccount(firstAccountName(it), it, AccountKinds.CURRENT)
        }
        change {
            addCustomer(userId)
            val customer = lock(userId)
            if (accounts(userId).isEmpty()) openCurrentAccount(customer, id, account, isFirst = true)
            customer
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
                if (!account.isOpen || !account.isCurrent) throw accountNotFound()
                if (!addCard(newCard(id, account, card, holderName))) throw idempotencyConflict()
                customer.nextVersion()
            }
            customer
        }
    }

    /** For good; the money stays on the account. What the card paid stays in the history, and its number is never given out again. */
    suspend fun closeCard(userId: UUID, cardId: String) {
        val id = uuid(cardId)
        changeWithClosedCards(userId) {
            val customer = lock(userId)
            val card = findCard(id) ?: throw cardNotFound()
            val account = findAccount(card.accountId)?.takeIf { it.userId == userId } ?: throw cardNotFound()
            // One that went with its account is closed already.
            val closing = listOf(card).filter { it.isOpen && account.isOpen }
            closing.forEach {
                closeCard(it.id, clock.millis())
                customer.nextVersion()
            }
            Closing(customer, closing)
        }
    }

    suspend fun setCardFrozen(userId: UUID, cardId: String, isFrozen: Boolean) {
        val id = uuid(cardId)
        change {
            val customer = lock(userId)
            val card =
                findCard(id)?.takeIf { it.isOpen && findAccount(it.accountId)?.isOpenOf(userId) == true }
                    ?: throw cardNotFound()
            if (card.isFrozen != isFrozen) {
                setCardFrozen(id, isFrozen)
                customer.nextVersion()
            }
            customer
        }
    }

    /** Runs [block] in a transaction and tells whoever it returns about the changes, if it made any. */
    private suspend fun change(block: AccountsRecords.() -> Customer) {
        val customer = store.transaction { block().also { if (it.isChanged) saveVersion(it) } }
        // After the transaction: whoever hears of the change must find it. Also the user's other devices.
        if (customer.isChanged) live.send(customer.userId, AccountsSignal.CHANGED)
    }

    private class Closing(val customer: Customer, val cards: List<CardRecord>)

    /** [change] for a [block] that closes cards: whoever charges them stops in the same transaction. */
    private suspend fun changeWithClosedCards(userId: UUID, block: AccountsRecords.() -> Closing) {
        var isHeard = false
        change {
            val closing = block()
            isHeard = closing.cards.isNotEmpty() && closedCards.onClosed(closing.cards.mapTo(mutableSetOf()) { it.id })
            closing.customer
        }
        if (isHeard) closedCards.announce(userId)
    }

    private fun AccountsRecords.lock(userId: UUID): Customer =
        lockCustomers(setOf(userId))[userId] ?: throw accountNotFound()

    /** Also a closed one. */
    private fun AccountsRecords.requireOwnAccount(id: UUID, userId: UUID): AccountRecord =
        findAccount(id)?.takeIf { it.userId == userId } ?: throw accountNotFound()

    private fun AccountRecord.isOpenOf(userId: UUID) = isOpen && this.userId == userId

    private fun AccountsRecords.openCurrentAccount(
        customer: Customer,
        id: UUID,
        account: ValidAccount,
        isFirst: Boolean,
    ) {
        openAccount(customer, id, account)
        if (isFirst) {
            val bonus = welcomeBonus(account.currency).amountMinor
            addLine(customer.newLine(id, bonus, TransactionKinds.WELCOME_BONUS, BANK_NAME, clock))
        } else {
            customer.nextVersion()
        }
    }

    private fun AccountsRecords.openAccount(
        customer: Customer,
        id: UUID,
        account: ValidAccount,
        savings: SavingsTerms? = null,
    ) {
        val opened = AccountRecord(
            id = id,
            userId = customer.userId,
            kind = account.kind,
            name = account.name,
            iban = newIban(numbers),
            currency = account.currency,
            openedAt = clock.millis(),
            savings = savings,
        )
        if (!addAccount(opened)) throw idempotencyConflict()
    }

    private fun AccountsRecords.newSavingsTerms(currency: Currency) = SavingsTerms(
        rateBasisPoints = checkNotNull(savingsRates()[currency.code]) { "Savings in ${currency.code} have no rate" },
        interestDueAt = nextMonthBegins(clock.instant()),
    )

    /** What is there and what it has earned until today goes to the current account, which is open as long as these are. */
    private fun AccountsRecords.emptySavings(customer: Customer, savings: AccountRecord) {
        payInterest(customer, savings, until = clock.instant(), clock)
        val left = balances(listOf(savings.id))[savings.id] ?: 0
        if (left == 0L) return
        val current = accounts(customer.userId).first { it.isOpen && it.isCurrent && it.currency == savings.currency }
        addLine(customer.newLine(savings.id, -left, TransactionKinds.TRANSFER_OUT, current.name, clock))
        addLine(customer.newLine(current.id, left, TransactionKinds.TRANSFER_IN, savings.name, clock))
    }

    private fun AccountsRecords.newCard(
        id: UUID,
        account: AccountRecord,
        card: ValidCard,
        holderName: String,
    ): CardRecord {
        val now = clock.instant()
        val expiry = now.atZone(ZoneOffset.UTC).plusYears(CARD_YEARS)
        return CardRecord(
            id = id,
            accountId = account.id,
            network = card.network,
            number = generateSequence { numbers.card(card.network) }.first { findCardByNumber(it) == null },
            expiryMonth = expiry.monthValue,
            expiryYear = expiry.year,
            cvv = numbers.digits(CVV_LENGTH),
            holder = holderName.uppercase(),
            isFrozen = false,
            name = card.name,
            issuedAt = now.toEpochMilli(),
        )
    }

    private companion object {
        const val PAGE_SIZE = 200
        const val CVV_LENGTH = 3
    }
}

private fun CardRecord.isFor(card: ValidCard): Boolean =
    accountId == card.accountId && network == card.network && name == card.name

private fun AccountRecord.toResponse(balanceMinor: Long) =
    AccountResponse(id.toString(), kind, name, iban, currency.code, balanceMinor, closedAt, savings?.rateBasisPoints)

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
    closedAt = closedAt,
)

private fun LedgerLine.toResponse() = TransactionResponse(
    id = id.toString(),
    accountId = accountId.toString(),
    amountMinor = amountMinor,
    kind = kind,
    title = title,
    occurredAt = occurredAt,
    version = version,
    paymentId = paymentId?.toString(),
    status = status,
    purpose = purpose,
    cardId = cardId?.toString(),
    categoryKey = categoryKey,
)

private fun accountNotFound() = notFound("This account")

private fun cardNotFound() = notFound("This card")

private fun currentRequired() =
    conflict(AccountsApiErrorCodes.CURRENT_REQUIRED, "Savings need a current account in their currency")

private fun currencyTaken() =
    conflict(AccountsApiErrorCodes.CURRENCY_TAKEN, "There is an account in this currency")

private fun identityRequired() = ApiException(
    HttpStatusCode.Forbidden,
    AccountsApiErrorCodes.IDENTITY_REQUIRED,
    "The identity isn't confirmed",
)

private fun idempotencyConflict() =
    conflict(AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT, "This id was used for something else")
