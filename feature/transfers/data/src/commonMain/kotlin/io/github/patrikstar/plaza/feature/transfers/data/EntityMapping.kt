package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.transfers.api.TransferKind
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.database.PaymentEntity
import io.github.patrikstar.plaza.feature.transfers.database.PersonTransferEntity
import io.github.patrikstar.plaza.feature.transfers.database.RecipientEntity
import io.github.patrikstar.plaza.feature.transfers.domain.Payment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.transfers.domain.Recipient
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientId
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * How a recipient's account is stored: a kind key and its value (IBAN without spaces, the card's
 * digits, or the user's id).
 */
internal enum class AccountKind(val key: String) {
    Iban("iban"),
    Card("card"),
    Person("person"),
}

internal fun RecipientAccount.kind(): AccountKind = when (this) {
    is RecipientAccount.BankAccount -> AccountKind.Iban
    is RecipientAccount.Card -> AccountKind.Card
    is RecipientAccount.Person -> AccountKind.Person
}

internal fun RecipientAccount.storedValue(): String = when (this) {
    is RecipientAccount.BankAccount -> iban.value
    is RecipientAccount.Card -> number.digits
    is RecipientAccount.Person -> userId
}

/** `null` for a kind from a newer app version, or a value that no longer parses. */
internal fun recipientAccount(kind: String, value: String): RecipientAccount? = when (kind) {
    AccountKind.Iban.key -> Iban.parse(value)?.let(RecipientAccount::BankAccount)
    AccountKind.Card.key -> value.takeIf(CardNumber::isLuhnValid)?.let { RecipientAccount.Card(CardNumber(it)) }
    AccountKind.Person.key -> RecipientAccount.Person(value)
    else -> null
}

internal fun RecipientEntity.toDomain(): Recipient? = recipientAccount(accountKind, accountValue)?.let {
    Recipient(RecipientId(id), name, it)
}

internal fun PaymentEntity.toDomain(timeZone: TimeZone): Payment? {
    val account = recipientAccount(accountKind, accountValue) ?: return null
    // A status from a newer app version: shown as still on its way rather than dropping the payment.
    val status = PaymentStatus.byKey(status) ?: PaymentStatus.Pending
    return Payment(
        id = PaymentId(id),
        accountId = AccountId(accountId),
        recipientName = recipientName,
        recipientAccount = account,
        amount = money(amountMinor, currencyCode),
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

/** `null` for a kind or a status from a newer app version: better no card than a wrong one. */
internal fun PersonTransferEntity.toSummary(myId: String?): TransferSummary? {
    return TransferSummary(
        kind = TransferKind.byKey(kind) ?: return null,
        amount = money(amountMinor, currencyCode),
        isPayerMe = payerId == myId,
        status = TransferStatus.byKey(status) ?: return null,
    )
}

internal fun money(amountMinor: Long, currencyCode: String) = Money(
    amountMinor,
    Currency(currencyCode, FRACTION_DIGITS),
)

/** Of every currency money moves in (`TransfersRules.CURRENCIES`). */
private const val FRACTION_DIGITS = 2
