package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.feature.banking.contract.AccountResponse
import io.github.patrikstar.plaza.feature.banking.contract.CardResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.banking.database.BankingAccountEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingCardEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingPaymentEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingRecipientEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity

internal fun AccountResponse.toEntity(position: Int) = BankingAccountEntity(
    id = id,
    name = name,
    iban = iban,
    currencyCode = currency,
    currencyFractionDigits = FRACTION_DIGITS,
    balanceMinor = balanceMinor,
    position = position,
)

internal fun CardResponse.toEntity(position: Int) = BankingCardEntity(
    id = id,
    accountId = accountId,
    network = network,
    number = number,
    expiryMonth = expiryMonth,
    expiryYear = expiryYear,
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
    position = position,
)

/** The server keeps one recipient per account, so the account is the id. */
internal fun RecipientResponse.toEntity() = BankingRecipientEntity(
    id = "${account.kind}:${account.value}",
    name = name,
    accountKind = account.kind,
    accountValue = account.value,
    lastUsedAt = lastUsedAt,
)

internal fun TransactionResponse.toEntity() = BankingTransactionEntity(
    id = id,
    accountId = accountId,
    amountMinor = amountMinor,
    kind = kind,
    title = title,
    searchText = SearchText.of(title, payment?.purpose),
    // The bank has no card purchases yet (ADR-036).
    categoryKey = null,
    cardId = null,
    occurredAt = occurredAt,
    paymentId = payment?.id,
)

/** @param accountId the account its line is on. */
internal fun PaymentResponse.toEntity(accountId: String, needsDelivery: Boolean) = BankingPaymentEntity(
    id = id,
    accountId = accountId,
    recipientName = recipientName,
    accountKind = recipient.kind,
    accountValue = recipient.value,
    amountMinor = amountMinor,
    status = status,
    rejection = rejection,
    purpose = purpose,
    reference = reference,
    sentAt = sentAt,
    settledAt = settledAt,
    needsDelivery = needsDelivery,
)

/** Of every currency an account can be opened in (`BankingRules.CURRENCIES`). */
private const val FRACTION_DIGITS = 2
