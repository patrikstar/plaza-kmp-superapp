package io.github.patrikstar.plaza.feature.split.data

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class InMemoryGroupRepositoryTest {

    @Test
    fun emitsSampleGroupsByDefault() = runTest {
        InMemoryGroupRepository().observeGroups().test {
            assertEquals(SampleGroups.all, awaitItem())
        }
    }

    @Test
    fun emitsGivenGroups() = runTest {
        val groups = SampleGroups.all.take(1)

        InMemoryGroupRepository(groups).observeGroups().test {
            assertEquals(groups, awaitItem())
        }
    }
}
