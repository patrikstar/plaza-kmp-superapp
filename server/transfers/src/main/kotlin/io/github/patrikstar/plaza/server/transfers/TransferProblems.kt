package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.refused

internal fun accountNotFound(): ApiException = notFound("This account")

internal fun personNotFound(): ApiException = notFound("This user")

internal fun requestNotFound(): ApiException = notFound("This request")

internal fun sameAccount(): ApiException = refused(TransfersApiErrorCodes.SAME_ACCOUNT, "Both ends are one account")

internal fun recipientNotFound(): ApiException =
    refused(TransfersApiErrorCodes.RECIPIENT_NOT_FOUND, "Nobody in Plaza has this account")

internal fun recipientCurrency(currency: Any): ApiException =
    refused(TransfersApiErrorCodes.RECIPIENT_CURRENCY, "It can't take $currency")

internal fun insufficientFunds(): ApiException =
    conflict(TransfersApiErrorCodes.INSUFFICIENT_FUNDS, "The account holds less")

internal fun requestClosed(): ApiException =
    conflict(TransfersApiErrorCodes.REQUEST_CLOSED, "The request was answered already")

internal fun holdRefused(): ApiException =
    conflict(TransfersApiErrorCodes.HOLD_REFUSED, "What the money is for can't be had any more")

internal fun codeExpired(): ApiException =
    refused(TransfersApiErrorCodes.CODE_EXPIRED, "The code is too old or spent")

internal fun idempotencyConflict(): ApiException =
    conflict(TransfersApiErrorCodes.IDEMPOTENCY_CONFLICT, "This id was used for something else")
