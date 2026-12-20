package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.database.AccountWithBalance
import io.github.patrikstar.plaza.feature.banking.database.BankingAccountEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingCardEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.database.CardPaymentRow
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.CardExpiry
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.CardNumber
import io.github.patrikstar.plaza.feature.banking.domain.TransactionId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal fun BankingAccountEntity.currency(): Currency = Currency(currencyCode, currencyFractionDigits)

internal fun AccountWithBalance.toDomain(): BankAccount = BankAccount(
    id = AccountId(account.id),
    name = account.name,
    iban = account.iban,
    balance = Money(balanceMinor, account.currency()),
)

internal fun BankingCardEntity.toDomain(): BankCard = BankCard(
    id = CardId(id),
    accountId = AccountId(accountId),
    // A network from a newer app version: drawn as the most common one rather than dropping the card.
    network = CardNetwork.byKey(network) ?: CardNetwork.Visa,
    number = CardNumber(number),
    expiry = CardExpiry(expiryMonth, expiryYear),
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
)

internal fun BankingTransactionEntity.toDomain(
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
)

/** A kind from a newer app version: shown by the side of the ledger it is on. */
private fun BankingTransactionEntity.kind(): TransactionKind =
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
