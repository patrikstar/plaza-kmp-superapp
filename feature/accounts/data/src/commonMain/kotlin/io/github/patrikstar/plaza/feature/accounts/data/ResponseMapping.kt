package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.accounts.database.AccountEntity
import io.github.patrikstar.plaza.feature.accounts.database.CardEntity
import io.github.patrikstar.plaza.feature.accounts.database.TransactionEntity
import io.github.patrikstar.plaza.shared.kernel.bankCurrency

internal fun AccountResponse.toEntity(position: Int) = AccountEntity(
    id = id,
    name = name,
    iban = iban,
    currencyCode = currency,
    currencyFractionDigits = bankCurrency(currency).fractionDigits,
    balanceMinor = balanceMinor,
    closedAt = closedAt,
    position = position,
    kind = kind,
    rateBasisPoints = rateBasisPoints,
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
    closedAt = closedAt,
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
