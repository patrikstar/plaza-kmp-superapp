package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.listenFor
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApi
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRatesResponse
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/**
 * My accounts on the server (ADR-036), as the signed-in user. Its error codes are `AccountsErrorCodes`. Every write can be
 * sent again after a lost answer.
 */
internal interface AccountsServer {
    suspend fun changes(after: Long): Outcome<AccountChangesResponse>

    suspend fun savingsRates(): Outcome<SavingsRatesResponse>

    suspend fun openAccount(id: AccountId, name: String, currency: Currency, kind: AccountKind): Outcome<Unit>

    suspend fun closeAccount(id: AccountId): Outcome<Unit>

    suspend fun issueCard(id: CardId, accountId: AccountId, network: CardNetwork, name: String?): Outcome<Unit>

    suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit>

    suspend fun closeCard(id: CardId): Outcome<Unit>

    /**
     * Calls [onChange] whenever there may be something new, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorAccountsServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : AccountsServer {
    private val http get() = client.http

    override suspend fun changes(after: Long): Outcome<AccountChangesResponse> =
        networkCall { http.get(AccountsApi.Changes(after)).body() }

    override suspend fun savingsRates(): Outcome<SavingsRatesResponse> =
        networkCall { http.get(AccountsApi.SavingsRates()).body() }

    override suspend fun openAccount(
        id: AccountId,
        name: String,
        currency: Currency,
        kind: AccountKind,
    ): Outcome<Unit> = networkCall {
        http.put(AccountsApi.Account(id.value)) { setBody(OpenAccountRequest(name, currency.code, kind.key)) }
    }

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> = networkCall {
        http.put(AccountsApi.AccountClosed(id.value))
    }

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> = networkCall {
        http.put(AccountsApi.Card(id.value)) { setBody(IssueCardRequest(accountId.value, network.key, name)) }
    }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> = networkCall {
        http.put(AccountsApi.CardFrozen(id.value)) { setBody(CardFrozenRequest(isFrozen)) }
    }

    override suspend fun closeCard(id: CardId): Outcome<Unit> = networkCall {
        http.put(AccountsApi.CardClosed(id.value))
    }

    override suspend fun listen(onChange: suspend () -> Unit) = live.listenFor(AccountsSignal.CHANGED, onChange)
}
