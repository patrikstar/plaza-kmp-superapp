package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.CacheControl
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.contentType
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.resources.delete
import io.ktor.server.resources.get
import io.ktor.server.resources.put
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.utils.io.readBuffer
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.io.readByteArray

internal fun Route.marketplaceRoutes(listings: ListingsService, photos: PhotosService, orders: OrdersService) {
    authenticate(ACCESS_TOKEN) {
        get<MarketplaceApi.Listings> { call.respond(listings.search(it)) }
        get<MarketplaceApi.MyListings> { call.respond(listings.mine(call.signedInUser().id)) }
        get<MarketplaceApi.Listing> { call.respond(listings.listing(it.id)) }
        put<MarketplaceApi.Listing> {
            listings.save(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<MarketplaceApi.Listing> {
            listings.remove(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        get<MarketplaceApi.Photo> {
            val jpeg = photos.photo(call.signedInUser().id, it.id, it.size)
            call.response.header(HttpHeaders.CacheControl, FOREVER)
            call.respondBytes(jpeg, ContentType.Image.JPEG)
        }
        get<MarketplaceApi.MyOrders> { call.respond(orders.mine(call.signedInUser().id)) }
        put<MarketplaceApi.Order.HandedOver> {
            orders.handOver(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        get<MarketplaceApi.Lockers> { call.respond(orders.lockers(it.text.orEmpty())) }
        put<MarketplaceApi.Order.Collected> {
            orders.collect(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<MarketplaceApi.Order.Received> {
            orders.receive(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<MarketplaceApi.Order.Cancelled> {
            orders.cancel(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        rateLimit(PHOTO_LIMIT) {
            put<MarketplaceApi.Photo> {
                if (!call.request.contentType().match(ContentType.Image.JPEG)) {
                    throw UnsupportedMediaTypeException(call.request.contentType())
                }
                // One byte more than allowed is enough to know: an endless body isn't read to its end.
                val jpeg = call.receiveChannel().readBuffer(photos.maxBytes(it.size) + 1L).readByteArray()
                photos.save(call.signedInUser().id, it.id, it.size, jpeg)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

/** Photos take room, and anybody can send them without ever publishing a listing. */
fun RateLimitConfig.marketplaceLimit() {
    register(PHOTO_LIMIT) {
        rateLimiter(limit = PHOTOS_PER_PERIOD, refillPeriod = PERIOD)
        requestKey { call -> call.signedInUser().id }
    }
}

private val PHOTO_LIMIT = RateLimitName("marketplace-photo")

/** Ten full listings: every photo is two requests. */
private const val PHOTOS_PER_PERIOD = 160
private val PERIOD = 10.minutes

/** `private`: it is an answer to a signed-in user, not one for a shared cache on the way. */
private val FOREVER = CacheControl.MaxAge(
    maxAgeSeconds = 365.days.inWholeSeconds.toInt(),
    visibility = CacheControl.Visibility.Private,
).toString() + ", immutable"
