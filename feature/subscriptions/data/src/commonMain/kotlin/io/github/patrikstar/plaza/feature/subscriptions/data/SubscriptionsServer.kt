package io.github.patrikstar.plaza.feature.subscriptions.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApi
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/** Subscriptions on the server (ADR-052), as the signed-in user. */
internal interface SubscriptionsServer {
    suspend fun subscriptions(): Outcome<SubscriptionsResponse>

    suspend fun services(): Outcome<ServicesResponse>

    suspend fun save(id: String, subscription: SubscriptionRequest): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>

    /**
     * Calls [onChange] whenever one of mine may have changed, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorSubscriptionsServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : SubscriptionsServer {
    private val http get() = client.http

    override suspend fun subscriptions(): Outcome<SubscriptionsResponse> =
        networkCall { http.get(SubscriptionsApi()).body() }

    override suspend fun services(): Outcome<ServicesResponse> =
        networkCall { http.get(SubscriptionsApi.Services()).body() }

    override suspend fun save(id: String, subscription: SubscriptionRequest): Outcome<Unit> = networkCall {
        http.put(SubscriptionsApi.Subscription(id)) { setBody(subscription) }
    }

    override suspend fun delete(id: String): Outcome<Unit> =
        networkCall { http.delete(SubscriptionsApi.Subscription(id)) }

    override suspend fun listen(onChange: suspend () -> Unit) {
        var isFirst = true
        live.listen { frame ->
            if (isFirst || frame == SubscriptionsSignal.CHANGED) onChange()
            isFirst = false
        }
    }
}
