package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** What the user pays for again and again (ADR-052). The server has it, and the device a complete copy. */
public interface SubscriptionsRepository {
    /**
     * All of them, the next payment first; follows every change. Fails when they were never loaded and can't be now: "not
     * loaded" is never shown as "none".
     */
    public fun observeSubscriptions(): Flow<List<Subscription>>

    /** The same as far as this device knows, without asking the server: empty until they are loaded. */
    public fun observeKnown(): Flow<List<Subscription>>

    /** Asks for them again; what is new comes to [observeSubscriptions]. */
    public suspend fun refresh(): Outcome<Unit>

    /** The catalogue by name. It fails as [observeSubscriptions] does. */
    public fun observeServices(): Flow<List<SubscriptionService>>

    /**
     * Adds a subscription under a new [id], or changes it. It can be repeated with the same id. Fails with
     * [SubscriptionsErrorCodes.CARD_UNUSABLE] when its card can't pay for it, among others.
     */
    public suspend fun save(id: SubscriptionId, draft: SubscriptionDraft): Outcome<Unit>

    /** It can be repeated. */
    public suspend fun remove(id: SubscriptionId): Outcome<Unit>
}
