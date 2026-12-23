package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentStatus
import io.github.patrikstar.plaza.feature.banking.database.BankingAccountEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingCardEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingRecipientEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.database.CardPaymentRow
import io.github.patrikstar.plaza.feature.banking.database.PaymentRow
import io.github.patrikstar.plaza.feature.banking.database.TransactionRow
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.CardExpiry
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.Payment
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.Recipient
import io.github.patrikstar.plaza.feature.banking.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.banking.domain.RecipientId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal fun BankingAccountEntity.currency(): Currency = Currency(currencyCode, currencyFractionDigits)

internal fun BankingAccountEntity.toDomain(timeZone: TimeZone): BankAccount = BankAccount(
    id = AccountId(id),
    name = name,
    iban = iban,
    balance = Money(balanceMinor, currency()),
    closedOn = closedAt?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone).date },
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
    name = name,
)

internal fun TransactionRow.toDomain(
    currency: Currency,
    cardNumber: String?,
    timeZone: TimeZone,
): BankTransaction = with(transaction) {
    BankTransaction(
        id = TransactionId(id),
        accountId = AccountId(accountId),
        amount = Money(amountMinor, currency),
        kind = kind(),
        title = title,
        categoryKey = categoryKey,
        cardLast4 = cardNumber?.let { CardNumber(it).last4 },
        occurredAt = Instant.fromEpochMilliseconds(occurredAt).toLocalDateTime(timeZone),
        paymentId = paymentId?.let(::PaymentId),
        paymentStatus = paymentStatus?.let(PaymentStatus::byKey),
    )
}

/** A kind from a newer app version: shown by the side of the ledger it is on. */
private fun BankingTransactionEntity.kind(): TransactionKind =
    TransactionKind.byKey(kind) ?: if (amountMinor > 0) TransactionKind.Income else TransactionKind.CardPayment

/** How a recipient's account is stored: a kind key and its value (IBAN without spaces, or the card's digits). */
internal enum class AccountKind(val key: String) {
    Iban("iban"),
    Card("card"),
}

internal fun RecipientAccount.kind(): AccountKind = when (this) {
    is RecipientAccount.BankAccount -> AccountKind.Iban
    is RecipientAccount.Card -> AccountKind.Card
}

internal fun RecipientAccount.storedValue(): String = when (this) {
    is RecipientAccount.BankAccount -> iban.value
    is RecipientAccount.Card -> number.digits
}

/** `null` for a kind from a newer app version, or a value that no longer parses. */
internal fun recipientAccount(kind: String, value: String): RecipientAccount? = when (kind) {
    AccountKind.Iban.key -> Iban.parse(value)?.let(RecipientAccount::BankAccount)
    AccountKind.Card.key -> value.takeIf(CardNumber::isLuhnValid)?.let { RecipientAccount.Card(CardNumber(it)) }
    else -> null
}

internal fun BankingRecipientEntity.toDomain(): Recipient? = recipientAccount(accountKind, accountValue)?.let {
    Recipient(RecipientId(id), name, it)
}

internal fun PaymentRow.toDomain(timeZone: TimeZone): Payment? = with(payment) {
    val account = recipientAccount(accountKind, accountValue) ?: return null
    // A status from a newer app version: shown as still on its way rather than dropping the payment.
    val status = PaymentStatus.byKey(status) ?: PaymentStatus.Pending
    Payment(
        id = PaymentId(id),
        accountId = AccountId(accountId),
        recipientName = recipientName,
        recipientAccount = account,
        amount = Money(amountMinor, Currency(currencyCode, currencyFractionDigits)),
        status = status,
        rejection = if (status == PaymentStatus.Rejected) {
            rejection?.let(PaymentRejection::byKey) ?: PaymentRejection.AccountClosed
        } else {
            null
        },
        purpose = purpose,
        sentAt = Instant.fromEpochMilliseconds(sentAt).toLocalDateTime(timeZone),
        settledAt = settledAt?.takeIf { status != PaymentStatus.Pending }
            ?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone) },
    )
}

/** `null` for a payment without a reference. */
internal fun PaymentRow.toReferencedPayment(): ReferencedPayment? = payment.reference?.let { reference ->
    ReferencedPayment(
        id = payment.id,
        reference = reference,
        amount = Money(payment.amountMinor, Currency(currencyCode, currencyFractionDigits)),
        status = when (PaymentStatus.byKey(payment.status)) {
            PaymentStatus.Completed -> ReferencedPaymentStatus.Completed
            PaymentStatus.Rejected -> ReferencedPaymentStatus.Rejected
            // `null`, from a newer app version: shown as still on its way, like in Banking itself.
            PaymentStatus.Pending, null -> ReferencedPaymentStatus.Pending
        },
    )
}

internal fun CardPaymentRow.toCardPayment(timeZone: TimeZone): CardPayment = CardPayment(
    id = transaction.id,
    merchant = transaction.title,
    // The ledger stores money out as negative; a payment is what was spent.
    amount = Money(-transaction.amountMinor, Currency(currencyCode, currencyFractionDigits)),
    date = Instant.fromEpochMilliseconds(transaction.occurredAt).toLocalDateTime(timeZone).date,
    categoryKey = transaction.categoryKey,
    cardLast4 = CardNumber(cardNumber).last4,
)
