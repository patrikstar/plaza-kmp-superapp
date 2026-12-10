package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Temporary [GroupRepository] backed by memory — lets presentation and both UIs be built before the backend exists.
 * Replaced later by a Ktor + database implementation; nothing outside this module will notice (it only sees the
 * interface). `internal`: other modules get it through DI (step 7.4), never by name.
 */
internal class InMemoryGroupRepository(
    initialGroups: List<Group> = SampleGroups.all,
) : GroupRepository {

    private val groups = MutableStateFlow(initialGroups)

    override fun observeGroups(): Flow<List<Group>> = groups.asStateFlow()
}
