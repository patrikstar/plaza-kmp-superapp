package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.marketplace.contract.SellerResponse
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import java.time.Clock
import java.util.UUID

/** What is for sale (ADR-050). Every write can be repeated: an app that never got the answer sends it again. */
internal class ListingsService(
    private val store: MarketplaceStore,
    private val users: UserDirectory,
    private val ledger: Ledger,
    private val clock: Clock,
) {
    suspend fun search(request: MarketplaceApi.Listings): ListingsResponse {
        val query = request.validated()
        val found = store.transaction { search(query) }
        // A full page may be the last one; then the next is empty.
        val next = found.lastOrNull()?.takeIf { found.size == query.limit }?.let { last ->
            val value = if (query.isCheapestFirst) last.details.price.amountMinor else last.publishedAt
            ListingCursor(value, last.id).encode()
        }
        return ListingsResponse(found.map { it.toSummary() }, next)
    }

    suspend fun mine(userId: UUID): MyListingsResponse =
        MyListingsResponse(store.transaction { listingsOf(userId) }.map { it.toSummary() })

    suspend fun listing(listingId: String): ListingResponse {
        val id = uuid(listingId)
        val listing = store.transaction { find(id) }?.takeIf { it.status != ListingStatus.Removed }
            ?: throw listingNotFound()
        val seller = users.find(listOf(listing.sellerId))[listing.sellerId] ?: throw listingNotFound()
        return listing.toResponse(SellerResponse(seller.id.toString(), seller.name))
    }

    suspend fun save(userId: UUID, listingId: String, request: ListingRequest) {
        val id = uuid(listingId)
        val details = request.validatedDetails()
        val photoIds = request.photoUuids()
        store.transaction {
            if (ledger.openAccounts(userId).none { it.currency == details.price.currency }) {
                throw conflict(MarketplaceApiErrorCodes.ACCOUNT_NEEDED, "No open account in ${details.price.currency}")
            }
            val existing = lock(id)
            when {
                existing == null -> {
                    val new = ListingRecord(id, userId, ListingStatus.Active, details, publishedAt = clock.millis())
                    // Somebody took the id a moment ago.
                    if (!add(new)) throw idTaken()
                }
                existing.sellerId != userId -> throw idTaken()
                existing.status == ListingStatus.Removed -> throw listingNotFound()
                existing.status != ListingStatus.Active -> throw listingReserved()
                else -> update(existing.copy(details = details))
            }
            val photos = lockPhotos(photoIds)
            val areUsable = photos.size == photoIds.size && photos.all { photo ->
                photo.ownerId == userId && (photo.listingId == null || photo.listingId == id) &&
                    photo.sizes.containsAll(PhotoSizes.ALL)
            }
            if (!areUsable) {
                throw validationFailed(listOf(FieldError("photoIds", MarketplaceApiErrorCodes.PHOTO_MISSING)))
            }
            setPhotos(id, photoIds)
        }
    }

    /** Nothing to do for one that is gone already. */
    suspend fun remove(userId: UUID, listingId: String) {
        val id = uuid(listingId)
        store.transaction {
            val listing = lock(id) ?: return@transaction
            if (listing.sellerId != userId) throw listingNotFound()
            if (listing.status == ListingStatus.Reserved) throw listingReserved()
            update(listing.copy(status = ListingStatus.Removed))
            // Whoever bought it still sees what it was.
            if (listing.status != ListingStatus.Sold) setPhotos(id, emptyList())
        }
    }
}

private fun ListingRecord.toSummary() = ListingSummaryResponse(
    id = id.toString(),
    title = details.title,
    priceMinor = details.price.amountMinor,
    currency = details.price.currency.code,
    category = details.category,
    condition = details.condition,
    city = details.city,
    coverPhotoId = photoIds.first().toString(),
    publishedAt = publishedAt,
    status = status.key,
)

private fun ListingRecord.toResponse(seller: SellerResponse) = ListingResponse(
    id = id.toString(),
    seller = seller,
    title = details.title,
    description = details.description,
    priceMinor = details.price.amountMinor,
    currency = details.price.currency.code,
    category = details.category,
    condition = details.condition,
    city = details.city,
    photoIds = photoIds.map(UUID::toString),
    publishedAt = publishedAt,
    status = status.key,
)

private fun listingNotFound() = notFound("This listing")

private fun listingReserved() =
    conflict(MarketplaceApiErrorCodes.LISTING_RESERVED, "Somebody has paid for this listing")

private fun idTaken() = conflict(ApiErrorCodes.VERSION_CONFLICT, "Another listing has this id")
