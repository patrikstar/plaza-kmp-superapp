package io.github.patrikstar.plaza.core.common.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class DurationsTest {

    @Test
    fun aStartedSecondCounts() {
        assertEquals(3, 3.seconds.inWholeSecondsRoundedUp())
        assertEquals(3, 2_001.milliseconds.inWholeSecondsRoundedUp())
        assertEquals(1, 1.milliseconds.inWholeSecondsRoundedUp())
        assertEquals(0, Duration.ZERO.inWholeSecondsRoundedUp())
    }
}
