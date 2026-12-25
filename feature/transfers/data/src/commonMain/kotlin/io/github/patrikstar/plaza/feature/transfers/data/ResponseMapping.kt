package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.transfers.database.PaymentEntity
import io.github.patrikstar.plaza.feature.transfers.database.PersonTransferEntity
import io.github.patrikstar.plaza.feature.transfers.database.RecipientEntity

/** The server keeps one recipient per account, so the account is the id. */
internal fun RecipientResponse.toEntity() = RecipientEntity(
    id = "${account.kind}:${account.value}",
    name = name,
    accountKind = account.kind,
    accountValue = account.value,
    lastUsedAt = lastUsedAt,
)

internal fun PaymentResponse.toEntity(needsDelivery: Boolean) = PaymentEntity(
    id = id,
    accountId = accountId,
    recipientName = recipientName,
    accountKind = recipient.kind,
    accountValue = recipient.value,
    amountMinor = amountMinor,
    currencyCode = currency,
    status = status,
    rejection = rejection,
    purpose = purpose,
    reference = reference,
    sentAt = sentAt,
    settledAt = settledAt,
    needsDelivery = needsDelivery,
)

internal fun PersonTransferResponse.toEntity() = PersonTransferEntity(
    id = id,
    kind = kind,
    payerId = payerId,
    receiverId = receiverId,
    amountMinor = amountMinor,
    currencyCode = currency,
    status = status,
)
