package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest as MoneyRequestDto
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest as PaymentRequestDto
import io.github.patrikstar.plaza.feature.transfers.contract.PersonResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RateResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApi
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersSignal
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentCode
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/**
 * Transfers on the server (ADR-036), as the signed-in user. Its error codes are `TransfersErrorCodes`. Every write can be
 * sent again after a lost answer.
 */
internal interface TransfersServer {
    suspend fun changes(after: Long): Outcome<TransferChangesResponse>

    suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate>

    suspend fun transfer(request: TransferRequest): Outcome<Unit>

    suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode>

    suspend fun pay(request: PaymentRequest): Outcome<Unit>

    suspend fun personCurrencies(personId: String): Outcome<Set<String>>

    suspend fun requestMoney(request: MoneyRequest): Outcome<Unit>

    suspend fun decline(id: TransferId): Outcome<Unit>

    suspend fun cancel(id: TransferId): Outcome<Unit>

    /**
     * Calls [onChange] whenever there may be something new, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorTransfersServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : TransfersServer {
    private val http get() = client.http

    override suspend fun changes(after: Long): Outcome<TransferChangesResponse> =
        networkCall { http.get(TransfersApi.Changes(after)).body() }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = networkCall {
        val response = http.get(TransfersApi.Rate(from.code, to.code)).body<RateResponse>()
        ExchangeRate.parse(from, to, response.rate)
    }

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = networkCall {
        http.put(TransfersApi.Own(request.key.value)) { setBody(request.toDto()) }
    }

    override suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode> = networkCall {
        val payment = TransfersApi.Payment(request.key.value)
        val response = http.post(TransfersApi.Payment.Code(payment)) { setBody(request.toDto()) }
        PaymentCode(length = response.body<PaymentCodeResponse>().codeLength)
    }

    override suspend fun pay(request: PaymentRequest): Outcome<Unit> = networkCall {
        http.put(TransfersApi.Payment(request.key.value)) { setBody(request.toDto()) }
    }

    override suspend fun personCurrencies(personId: String): Outcome<Set<String>> = networkCall {
        http.get(TransfersApi.Person(personId)).body<PersonResponse>().currencies.toSet()
    }

    override suspend fun requestMoney(request: MoneyRequest): Outcome<Unit> = networkCall {
        http.put(TransfersApi.Request(request.key.value)) {
            setBody(MoneyRequestDto(request.payerId, request.amount.amountMinor, request.amount.currency.code))
        }
    }

    override suspend fun decline(id: TransferId): Outcome<Unit> = networkCall {
        http.put(TransfersApi.Request.Declined(TransfersApi.Request(id.value)))
    }

    override suspend fun cancel(id: TransferId): Outcome<Unit> = networkCall {
        http.put(TransfersApi.Request.Cancelled(TransfersApi.Request(id.value)))
    }

    override suspend fun listen(onChange: suspend () -> Unit) {
        var isFirst = true
        live.listen { frame ->
            if (isFirst || frame == TransfersSignal.CHANGED) onChange()
            isFirst = false
        }
    }

    private fun TransferRequest.toDto() = OwnTransferRequest(
        fromAccountId = from.value,
        toAccountId = to.value,
        amountMinor = quote.debit.amountMinor,
        rate = quote.rate?.toPlainString(),
    )

    private fun PaymentRequest.toDto() = PaymentRequestDto(
        fromAccountId = from.value,
        recipientName = recipientName,
        recipient = RecipientAccountDto(recipientAccount.kind().key, recipientAccount.storedValue()),
        amountMinor = amount.amountMinor,
        purpose = purpose,
        reference = reference,
        saveRecipient = saveRecipient,
        requestId = requestId,
        heldFor = heldFor,
        heldTerms = heldTerms,
        code = code,
    )
}
