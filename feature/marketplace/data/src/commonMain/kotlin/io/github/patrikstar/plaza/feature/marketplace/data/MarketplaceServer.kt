package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.put
import io.ktor.client.plugins.timeout
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.time.Duration.Companion.minutes

/** The marketplace on the server (ADR-050), as the signed-in user. Its error codes are `MarketplaceErrorCodes`. */
internal interface MarketplaceServer {
    suspend fun listings(query: MarketplaceApi.Listings): Outcome<ListingsResponse>

    suspend fun myListings(): Outcome<MyListingsResponse>

    suspend fun listing(id: String): Outcome<ListingResponse>

    suspend fun save(id: String, listing: ListingRequest): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>

    /** @param size one of `PhotoSizes`. */
    suspend fun savePhoto(id: String, size: String, jpeg: ByteArray): Outcome<Unit>

    suspend fun lockers(text: String?): Outcome<LockersResponse>

    suspend fun orders(): Outcome<MyOrdersResponse>

    suspend fun handOver(orderId: String): Outcome<Unit>

    suspend fun collect(orderId: String): Outcome<Unit>

    suspend fun confirmReceived(orderId: String): Outcome<Unit>

    suspend fun cancel(orderId: String): Outcome<Unit>

    /**
     * Calls [onChange] whenever one of my orders may have changed, first of all when the connection opens. Throws when it
     * can't be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorMarketplaceServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : MarketplaceServer {
    private val http get() = client.http

    override suspend fun listings(query: MarketplaceApi.Listings): Outcome<ListingsResponse> =
        networkCall { http.get(query).body() }

    override suspend fun myListings(): Outcome<MyListingsResponse> =
        networkCall { http.get(MarketplaceApi.MyListings()).body() }

    override suspend fun listing(id: String): Outcome<ListingResponse> =
        networkCall { http.get(MarketplaceApi.Listing(id)).body() }

    override suspend fun save(id: String, listing: ListingRequest): Outcome<Unit> = networkCall {
        http.put(MarketplaceApi.Listing(id)) { setBody(listing) }
    }

    override suspend fun delete(id: String): Outcome<Unit> = networkCall { http.delete(MarketplaceApi.Listing(id)) }

    override suspend fun savePhoto(id: String, size: String, jpeg: ByteArray): Outcome<Unit> = networkCall {
        http.put(MarketplaceApi.Photo(id, size)) {
            // A megabyte takes longer than a usual request where the connection is slow.
            timeout { requestTimeoutMillis = UPLOAD_TIMEOUT.inWholeMilliseconds }
            contentType(ContentType.Image.JPEG)
            setBody(jpeg)
        }
    }

    override suspend fun lockers(text: String?): Outcome<LockersResponse> =
        networkCall { http.get(MarketplaceApi.Lockers(text = text)).body() }

    override suspend fun orders(): Outcome<MyOrdersResponse> =
        networkCall { http.get(MarketplaceApi.MyOrders()).body() }

    override suspend fun handOver(orderId: String): Outcome<Unit> =
        networkCall { http.put(MarketplaceApi.Order.HandedOver(MarketplaceApi.Order(orderId))) }

    override suspend fun collect(orderId: String): Outcome<Unit> =
        networkCall { http.put(MarketplaceApi.Order.Collected(MarketplaceApi.Order(orderId))) }

    override suspend fun confirmReceived(orderId: String): Outcome<Unit> =
        networkCall { http.put(MarketplaceApi.Order.Received(MarketplaceApi.Order(orderId))) }

    override suspend fun cancel(orderId: String): Outcome<Unit> =
        networkCall { http.put(MarketplaceApi.Order.Cancelled(MarketplaceApi.Order(orderId))) }

    override suspend fun listen(onChange: suspend () -> Unit) {
        var isFirst = true
        live.listen { frame ->
            if (isFirst || frame == MarketplaceSignal.CHANGED) onChange()
            isFirst = false
        }
    }
}

private val UPLOAD_TIMEOUT = 1.minutes
