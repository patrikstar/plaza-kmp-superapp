package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Temporary [GroupRepository] backed by memory — lets presentation and both UIs be built before the backend exists.
 * Replaced later by a Ktor + database implementation; nothing outside this module will notice (it only sees the
 * interface). `internal`: other modules get it through DI (step 7.4), never by name.
 *
 * One state holds the details of every group; the list is derived from it, so list and details can never disagree.
 */
internal class InMemoryGroupRepository(
    initialDetails: List<GroupDetails> = SampleGroups.details,
) : GroupRepository {

    private val details = MutableStateFlow(initialDetails)

    override fun observeGroups(): Flow<List<Group>> = details.map { all -> all.map { it.group } }

    // distinctUntilChanged: a change in ANOTHER group must not re-render this group's screen.
    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        details.map { all -> all.firstOrNull { it.group.id == id } }.distinctUntilChanged()
}
