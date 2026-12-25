package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** What people sell to each other (ADR-050). The server has it; the device keeps the last of the feed, and all of mine. */
public interface MarketplaceRepository {
    /**
     * Up to [limit] listings that match [query], after the page that ended with [after] (`null`: from the first). Without
     * a connection the whole feed starts with the listings saved on this device; anything else fails.
     */
    public suspend fun page(query: ListingQuery, after: String?, limit: Int): Outcome<ListingPage>

    /** Emits whenever I have published, changed or taken down a listing, so loaded pages can be reloaded. */
    public fun observeChanges(): Flow<Unit>

    /**
     * All of mine, the newest first; follows every change made here. Fails when they were never loaded and can't be now:
     * "not loaded" is never shown as "none".
     */
    public fun observeMine(): Flow<List<ListingSummary>>

    public suspend fun listing(id: ListingId): Outcome<Listing>

    /**
     * Publishes a listing under a new [id], or changes mine. It can be repeated with the same id. Fails with
     * [MarketplaceErrorCodes.ACCOUNT_NEEDED], among others.
     */
    public suspend fun save(id: ListingId, draft: ListingDraft): Outcome<Unit>

    /** Nobody sees it any more. It can be repeated. */
    public suspend fun takeDown(id: ListingId): Outcome<Unit>
}
