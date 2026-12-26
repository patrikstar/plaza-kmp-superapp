package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSorts
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceRules
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.marketplace.contract.SellerResponse
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlin.time.Clock

/** The marketplace of the demo (ADR-050): a few people sell things, and the user can, too. */
internal class DemoMarketplace(
    private val clock: Clock,
    private val accounts: DemoAccounts,
    private val demoPhotos: DemoPhotos,
    happen: Happen,
    endHold: (paymentId: String, isReleased: Boolean) -> Unit,
) {
    private val listings = demoListings(clock.now()).associateByTo(LinkedHashMap()) { it.id }
    val orders = DemoOrders(clock, listings, accounts, happen, endHold)

    /** The user's own, by id and size. */
    private val photos = mutableMapOf<Pair<String, String>, ByteArray>()

    suspend fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(3)
        return when (request.path.getOrNull(2)) {
            "listings" -> when (id) {
                null -> DemoAnswer.ok(ListingsResponse.serializer(), search(request.query))
                "mine" -> DemoAnswer.ok(MyListingsResponse.serializer(), MyListingsResponse(mine()))
                else -> listing(id, request)
            }
            "lockers" -> DemoAnswer.ok(LockersResponse.serializer(), findLockers(request.query["q"].orEmpty()))
            "orders" -> if (id == null) {
                DemoAnswer.ok(MyOrdersResponse.serializer(), orders.mine())
            } else {
                orders.answer(id, step = request.path.getOrNull(4).orEmpty())
            }
            "photos" -> photo(id.orEmpty(), request.path.getOrNull(4).orEmpty(), request)
            else -> DemoAnswer.notFound
        }
    }

    private fun search(query: Parameters): ListingsResponse {
        val words = query["q"].orEmpty().lowercase().split(' ').filter(String::isNotEmpty)
        val found = listings.values.filter { listing ->
            val text = "${listing.title} ${listing.description}".lowercase()
            listing.status == ListingStatuses.ACTIVE && words.all(text::contains) &&
                query.allows("category", listing.category) &&
                query.allows("condition", listing.condition) &&
                query.allows("currency", listing.currency) &&
                listing.priceMinor >= (query["minPrice"]?.toLong() ?: 0) &&
                listing.priceMinor <= (query["maxPrice"]?.toLong() ?: Long.MAX_VALUE)
        }
        val sorted = if (query["sort"] == ListingSorts.CHEAPEST) {
            found.sortedBy { it.priceMinor }
        } else {
            found.sortedByDescending { it.publishedAt }
        }
        // The cursor is an index: nobody else changes the list meanwhile.
        val from = (query["after"]?.toInt() ?: 0).coerceAtMost(sorted.size)
        val to = minOf(from + (query["limit"]?.toInt() ?: MarketplaceRules.DEFAULT_PAGE_SIZE), sorted.size)
        return ListingsResponse(
            listings = sorted.subList(from, to).map { it.toSummary() },
            next = if (to < sorted.size) to.toString() else null,
        )
    }

    private fun mine() =
        listings.values.filter { it.seller == DemoUser }.sortedByDescending { it.publishedAt }.map { it.toSummary() }

    private fun listing(id: String, request: DemoRequest): DemoAnswer {
        val existing = listings[id]
        val isMine = existing == null || existing.seller == DemoUser
        return when {
            request.method == HttpMethod.Get ->
                existing?.let { DemoAnswer.ok(ListingResponse.serializer(), it) } ?: DemoAnswer.notFound
            !isMine -> DemoAnswer.notFound
            existing?.status == ListingStatuses.RESERVED ->
                DemoAnswer.problem(HttpStatusCode.Conflict, MarketplaceApiErrorCodes.LISTING_RESERVED)
            request.method == HttpMethod.Put -> save(id, existing, request.read(ListingRequest.serializer()))
            request.method == HttpMethod.Delete -> {
                // The order still shows what was sold.
                listings.remove(id)?.takeIf { it.status != ListingStatuses.SOLD }?.photoIds?.forEach(::removePhoto)
                DemoAnswer.done
            }
            else -> DemoAnswer.notFound
        }
    }

    /** The form has already checked the texts. */
    private fun save(id: String, existing: ListingResponse?, request: ListingRequest): DemoAnswer {
        val known = existing?.photoIds.orEmpty()
        val hasPhotos = request.photoIds.isNotEmpty() &&
            request.photoIds.all { photo -> photo in known || PhotoSizes.ALL.all { photo to it in photos } }
        if (!hasPhotos) return DemoAnswer.problem(HttpStatusCode.UnprocessableEntity, ApiErrorCodes.VALIDATION_FAILED)
        if (accounts.findOpenIn(request.currency) == null) {
            return DemoAnswer.problem(HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ACCOUNT_NEEDED)
        }
        (known - request.photoIds.toSet()).forEach(::removePhoto)
        listings[id] = ListingResponse(
            id = id,
            seller = DemoUser,
            title = request.title,
            description = request.description,
            priceMinor = request.priceMinor,
            currency = request.currency,
            category = request.category,
            condition = request.condition,
            city = request.city,
            photoIds = request.photoIds,
            publishedAt = existing?.publishedAt ?: clock.now().toEpochMilliseconds(),
        )
        return DemoAnswer.done
    }

    private suspend fun photo(id: String, size: String, request: DemoRequest): DemoAnswer = when (request.method) {
        HttpMethod.Put -> {
            photos.getOrPut(id to size) { request.body }
            DemoAnswer.done
        }
        HttpMethod.Get -> photos[id to size]?.let { DemoAnswer.picture(ContentType.Image.JPEG, it) }
            // They are small enough to be their own previews.
            ?: id.takeIf { it in demoPhotoIds }?.let { demoPhotos.read(it) }
                ?.let { DemoAnswer.picture(ContentType.Image.WEBP, it) }
            ?: DemoAnswer.notFound
        else -> DemoAnswer.notFound
    }

    private fun removePhoto(id: String) = PhotoSizes.ALL.forEach { photos.remove(id to it) }
}

private fun Parameters.allows(name: String, value: String): Boolean = this[name].let { it == null || it == value }

private fun ListingResponse.toSummary() = ListingSummaryResponse(
    id = id,
    title = title,
    priceMinor = priceMinor,
    currency = currency,
    category = category,
    condition = condition,
    city = city,
    coverPhotoId = photoIds.first(),
    publishedAt = publishedAt,
    status = status,
)

/** The id is the one Auth gives the demo's session: the app compares them to know the user's own listings. */
internal val DemoUser = SellerResponse(id = "demo", name = "Olena Koval")
