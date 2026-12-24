package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.CardExpiry
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.CardPayment
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionStatus
import io.github.patrikstar.plaza.feature.accounts.database.AccountEntity
import io.github.patrikstar.plaza.feature.accounts.database.CardEntity
import io.github.patrikstar.plaza.feature.accounts.database.CardPaymentRow
import io.github.patrikstar.plaza.feature.accounts.database.TransactionEntity
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal fun AccountEntity.currency(): Currency = Currency(currencyCode, currencyFractionDigits)

internal fun AccountEntity.toDomain(timeZone: TimeZone): BankAccount = BankAccount(
    id = AccountId(id),
    name = name,
    iban = iban,
    balance = Money(balanceMinor, currency()),
    closedOn = closedAt?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone).date },
)

internal fun CardEntity.toDomain(): BankCard = BankCard(
    id = CardId(id),
    accountId = AccountId(accountId),
    // A network from a newer app version: drawn as the most common one rather than dropping the card.
    network = CardNetwork.byKey(network) ?: CardNetwork.Visa,
    number = CardNumber(number),
    expiry = CardExpiry(expiryMonth, expiryYear),
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
    name = name,
)

internal fun TransactionEntity.toDomain(
    currency: Currency,
    cardNumber: String?,
    timeZone: TimeZone,
): BankTransaction = BankTransaction(
    id = TransactionId(id),
    accountId = AccountId(accountId),
    amount = Money(amountMinor, currency),
    kind = kind(),
    title = title,
    categoryKey = categoryKey,
    cardLast4 = cardNumber?.let { CardNumber(it).last4 },
    occurredAt = Instant.fromEpochMilliseconds(occurredAt).toLocalDateTime(timeZone),
    paymentId = paymentId,
    status = status?.let(TransactionStatus::byKey),
)

/** A kind from a newer app version: shown by the side of the ledger it is on. */
private fun TransactionEntity.kind(): TransactionKind =
    TransactionKind.byKey(kind) ?: if (amountMinor > 0) TransactionKind.Income else TransactionKind.CardPayment

internal fun CardPaymentRow.toCardPayment(timeZone: TimeZone): CardPayment = CardPayment(
    id = transaction.id,
    merchant = transaction.title,
    // The ledger stores money out as negative; a payment is what was spent.
    amount = Money(-transaction.amountMinor, Currency(currencyCode, currencyFractionDigits)),
    date = Instant.fromEpochMilliseconds(transaction.occurredAt).toLocalDateTime(timeZone).date,
    categoryKey = transaction.categoryKey,
    cardLast4 = CardNumber(cardNumber).last4,
)
