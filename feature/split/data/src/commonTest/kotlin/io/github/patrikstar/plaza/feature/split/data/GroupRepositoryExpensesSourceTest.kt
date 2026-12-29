package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class GroupRepositoryExpensesSourceTest {

    private val database = inMemoryDatabase()
    private val repository = RoomGroupRepository(
        dao = database.splitDao(),
        transactions = database.transactions(),
        sync = database.splitSync(),
        newId = { error("Nothing new is made here") },
    )
    private val source = GroupRepositoryExpensesSource(repository)

    @AfterTest
    fun close() = database.close()

    @Test
    fun aRemovedMemberIsGoneFromThePeople() = runTest {
        database.splitDao().insertSampleGroups()
        assertTrue(source.observePeople().first { it.isNotEmpty() }.any { it.name == "Anna" })

        repository.removeMember(GroupId("berlin"), MemberId("anna"), MemberRemoval.KeepShares)

        assertTrue(source.observePeople().first { it.isNotEmpty() }.none { it.name == "Anna" })
    }
}
