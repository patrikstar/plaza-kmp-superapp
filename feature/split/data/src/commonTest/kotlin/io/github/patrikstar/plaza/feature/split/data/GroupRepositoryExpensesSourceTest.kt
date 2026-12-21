package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.api.SplitGroupMember
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class GroupRepositoryExpensesSourceTest {

    private val database = inMemoryDatabase()
    private val repository = RoomGroupRepository(
        dao = database.splitDao(),
        transactions = database.transactions(),
        newId = { error("Nothing new is made here") },
        demoGroups = SampleGroups.details,
    )
    private val source = GroupRepositoryExpensesSource(repository)

    @AfterTest
    fun close() = database.close()

    @Test
    fun groupMembersAreEveryoneButMe() = runTest {
        val groups = source.observeGroupMembers().first()

        assertEquals(repository.observeGroups().first().map { it.id.value }, groups.map { it.groupId })
        assertTrue(groups.flatMap { it.members }.none { it.id == "me" })
        assertEquals("KotlinConf Berlin", groups.first { it.groupId == "berlin" }.groupName)
    }

    @Test
    fun aRemovedMemberIsMarkedButGoneFromThePeople() = runTest {
        repository.removeMember(GroupId("berlin"), MemberId("anna"), MemberRemoval.KeepShares)

        val berlin = source.observeGroupMembers().first().first { it.groupId == "berlin" }

        assertEquals(listOf(SplitGroupMember("anna", "Anna", isRemoved = true)), berlin.members)
        assertTrue(source.observePeople().first().none { it.name == "Anna" })
    }
}
