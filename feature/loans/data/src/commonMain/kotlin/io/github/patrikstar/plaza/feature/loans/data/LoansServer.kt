package io.github.patrikstar.plaza.feature.loans.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.listenFor
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansApi
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansSignal
import io.github.patrikstar.plaza.feature.loans.contract.RepayLoanRequest
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/** Loans on the server (ADR-055), as the signed-in user. */
internal interface LoansServer {
    suspend fun loans(): Outcome<LoansResponse>

    suspend fun terms(): Outcome<LoanTermsResponse>

    suspend fun apply(id: String, application: LoanApplicationRequest): Outcome<Unit>

    suspend fun acceptOffer(id: String): Outcome<Unit>

    suspend fun declineOffer(id: String): Outcome<Unit>

    suspend fun payDue(id: String): Outcome<Unit>

    suspend fun repay(id: String, payoffMinor: Long): Outcome<Unit>

    /**
     * Calls [onChange] whenever one of mine may have changed, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorLoansServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : LoansServer {
    private val http get() = client.http

    override suspend fun loans(): Outcome<LoansResponse> = networkCall { http.get(LoansApi()).body() }

    override suspend fun terms(): Outcome<LoanTermsResponse> = networkCall { http.get(LoansApi.Terms()).body() }

    override suspend fun apply(id: String, application: LoanApplicationRequest): Outcome<Unit> = networkCall {
        http.put(LoansApi.Application(id)) { setBody(application) }
    }

    override suspend fun acceptOffer(id: String): Outcome<Unit> = networkCall { http.put(LoansApi.OfferAccepted(id)) }

    override suspend fun declineOffer(id: String): Outcome<Unit> = networkCall { http.put(LoansApi.OfferDeclined(id)) }

    override suspend fun payDue(id: String): Outcome<Unit> = networkCall { http.put(LoansApi.DuePaid(id)) }

    override suspend fun repay(id: String, payoffMinor: Long): Outcome<Unit> = networkCall {
        http.put(LoansApi.Repaid(id)) { setBody(RepayLoanRequest(payoffMinor)) }
    }

    override suspend fun listen(onChange: suspend () -> Unit) = live.listenFor(LoansSignal.CHANGED, onChange)
}
