package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.accounts.database.AccountEntity
import io.github.patrikstar.plaza.feature.accounts.database.CardEntity
import io.github.patrikstar.plaza.feature.accounts.database.TransactionEntity

internal fun AccountResponse.toEntity(position: Int) = AccountEntity(
    id = id,
    name = name,
    iban = iban,
    currencyCode = currency,
    currencyFractionDigits = FRACTION_DIGITS,
    balanceMinor = balanceMinor,
    closedAt = closedAt,
    position = position,
)

internal fun CardResponse.toEntity(position: Int) = CardEntity(
    id = id,
    accountId = accountId,
    network = network,
    number = number,
    expiryMonth = expiryMonth,
    expiryYear = expiryYear,
    cvv = cvv,
    holder = holder,
    isFrozen = isFrozen,
    name = name,
    position = position,
)

internal fun TransactionResponse.toEntity() = TransactionEntity(
    id = id,
    accountId = accountId,
    amountMinor = amountMinor,
    kind = kind,
    title = title,
    searchText = SearchText.of(title, purpose),
    categoryKey = categoryKey,
    cardId = cardId,
    occurredAt = occurredAt,
    paymentId = paymentId,
    status = status,
)

/** Of every currency an account can be opened in (`AccountsRules.CURRENCIES`). */
private const val FRACTION_DIGITS = 2
