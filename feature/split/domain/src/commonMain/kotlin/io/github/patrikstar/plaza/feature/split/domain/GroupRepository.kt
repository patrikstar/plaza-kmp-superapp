package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * Source of groups for the current user.
 *
 * Observed as a Flow (not a one-shot `suspend fun`): the list changes when an expense is added on this
 * device, when sync brings server data, or when the cache is refreshed — the UI just follows.
 */
public interface GroupRepository {
    public fun observeGroups(): Flow<List<Group>>

    /**
     * One group with members and expenses. Emits `null` when there is no such group (deleted on another device,
     * or a stale deep link) — the screen shows the blocking "not found" dialog (ADR-017).
     */
    public fun observeGroupDetails(id: GroupId): Flow<GroupDetails?>

    /**
     * Adds [expense] as the group's newest expense. Observers of the group (its details and the groups list) get
     * the new expense and the recomputed balance.
     *
     * Fails (never throws) when the group doesn't exist or the expense doesn't fit it (payer / participants not
     * members, another currency), with an ADR-009 code in the [Outcome.Failure].
     */
    public suspend fun addExpense(groupId: GroupId, expense: NewExpense): Outcome<Unit>
}
