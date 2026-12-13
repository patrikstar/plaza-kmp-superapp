package io.github.patrikstar.plaza.feature.split.domain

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
     * or a stale deep link) — the screen shows "not found" instead of failing.
     */
    public fun observeGroupDetails(id: GroupId): Flow<GroupDetails?>
}
