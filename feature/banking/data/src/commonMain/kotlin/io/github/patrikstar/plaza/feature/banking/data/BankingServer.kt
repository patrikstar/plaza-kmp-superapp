package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.banking.contract.BankingApi
import io.github.patrikstar.plaza.feature.banking.contract.BankingSignal
import io.github.patrikstar.plaza.feature.banking.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest as PaymentRequestDto
import io.github.patrikstar.plaza.feature.banking.contract.RateResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.banking.contract.TransferRequest as TransferRequestDto
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/**
 * The bank on the server (ADR-036), as the signed-in user. Its error codes are `BankingErrorCodes`. Every write can be
 * sent again after a lost answer.
 */
internal interface BankingServer {
    suspend fun changes(after: Long): Outcome<ChangesResponse>

    suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate>

    suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit>

    suspend fun closeAccount(id: AccountId): Outcome<Unit>

    suspend fun issueCard(id: CardId, accountId: AccountId, network: CardNetwork, name: String?): Outcome<Unit>

    suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit>

    suspend fun transfer(request: TransferRequest): Outcome<Unit>

    suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode>

    suspend fun pay(request: PaymentRequest): Outcome<Unit>

    /**
     * Calls [onChange] whenever there may be something new, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorBankingServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : BankingServer {
    private val http get() = client.http

    override suspend fun changes(after: Long): Outcome<ChangesResponse> =
        networkCall { http.get(BankingApi.Changes(after)).body() }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = networkCall {
        val response = http.get(BankingApi.Rate(from.code, to.code)).body<RateResponse>()
        ExchangeRate.parse(from, to, response.rate)
    }

    override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> = networkCall {
        http.put(BankingApi.Account(id.value)) { setBody(OpenAccountRequest(name, currency.code)) }
    }

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> = networkCall {
        http.put(BankingApi.AccountClosed(id.value))
    }

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> = networkCall {
        http.put(BankingApi.Card(id.value)) { setBody(IssueCardRequest(accountId.value, network.key, name)) }
    }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> = networkCall {
        http.put(BankingApi.CardFrozen(id.value)) { setBody(CardFrozenRequest(isFrozen)) }
    }

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = networkCall {
        http.put(BankingApi.Transfer(request.key.value)) { setBody(request.toDto()) }
    }

    override suspend fun requestCode(request: PaymentRequest): Outcome<PaymentCode> = networkCall {
        val payment = BankingApi.Payment(request.key.value)
        val response = http.post(BankingApi.Payment.Code(payment)) { setBody(request.toDto()) }
        PaymentCode(length = response.body<PaymentCodeResponse>().codeLength)
    }

    override suspend fun pay(request: PaymentRequest): Outcome<Unit> = networkCall {
        http.put(BankingApi.Payment(request.key.value)) { setBody(request.toDto()) }
    }

    override suspend fun listen(onChange: suspend () -> Unit) {
        var isFirst = true
        live.listen { frame ->
            if (isFirst || frame == BankingSignal.CHANGED) onChange()
            isFirst = false
        }
    }

    private fun TransferRequest.toDto() = TransferRequestDto(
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
        code = code,
    )
}
