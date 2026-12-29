package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** What people sell to each other (ADR-050). The server has it; the device keeps the last of the feed, all of mine and all orders. */
public interface MarketplaceRepository {
    /**
     * Up to [limit] listings that match [query], after the page that ended with [after] (`null`: from the first). Without
     * a connection the whole feed starts with the listings saved on this device; anything else fails.
     */
    public suspend fun page(query: ListingQuery, after: String?, limit: Int): Outcome<ListingPage>

    /**
     * Emits whenever I have published, changed or taken down a listing, or one of my orders has moved on, so loaded
     * listings can be reloaded.
     */
    public fun observeChanges(): Flow<Unit>

    /**
     * All of mine, the newest first; follows every change made here. Fails when they were never loaded and can't be now:
     * "not loaded" is never shown as "none".
     */
    public fun observeMine(): Flow<List<ListingSummary>>

    /** Asks for my listings and orders again; what is new comes to [observeMine] and [observeOrders]. */
    public suspend fun refresh(): Outcome<Unit>

    public suspend fun listing(id: ListingId): Outcome<Listing>

    /**
     * Publishes a listing under a new [id], or changes mine. It can be repeated with the same id. Fails with
     * [MarketplaceErrorCodes.ACCOUNT_NEEDED], among others.
     */
    public suspend fun save(id: ListingId, draft: ListingDraft): Outcome<Unit>

    /** Nobody sees it any more. It can be repeated. Fails with [MarketplaceErrorCodes.LISTING_RESERVED], among others. */
    public suspend fun takeDown(id: ListingId): Outcome<Unit>

    /**
     * Everything I have bought or sold, the newest first; follows both people's steps. It fails as [observeMine] does. An
     * order begins with a payment that Transfers holds.
     */
    public fun observeOrders(): Flow<List<Order>>

    /** Where a purchase can be sent: those with every word of [text] in the city or the address, or all of them. */
    public suspend fun lockers(text: String): Outcome<List<Locker>>

    /** The seller has given it, or put the parcel into a locker. Each step can be repeated, and fails with [MarketplaceErrorCodes.ORDER_MOVED_ON]. */
    public suspend fun handOver(id: OrderId): Outcome<Unit>

    /** The buyer takes the parcel out of the locker. */
    public suspend fun collect(id: OrderId): Outcome<Unit>

    /** The buyer has it, and the seller gets the money. */
    public suspend fun confirmReceived(id: OrderId): Outcome<Unit>

    /** The buyer gets the money back. */
    public suspend fun cancel(id: OrderId): Outcome<Unit>
}
