package io.github.patrikstar.plaza.core.common.state

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.MutableStateFlow

class UpdateAndReturnTest {

    @Test
    fun writesNewStateAndReturnsResult() {
        val counter = MutableStateFlow(1)

        val previous = counter.updateAndReturn { it + 1 to it }

        assertEquals(1, previous)
        assertEquals(2, counter.value)
    }

    @Test
    fun retriesOnTheLatestStateWhenAnotherWriteGetsIn() {
        val counter = MutableStateFlow(0)
        var attempts = 0

        val seen = counter.updateAndReturn { current ->
            if (++attempts == 1) counter.value = 10 // a concurrent write between read and compare-and-set
            current + 1 to current
        }

        assertEquals(2, attempts)
        assertEquals(10, seen)
        assertEquals(11, counter.value)
    }

    @Test
    fun throwingTransformWritesNothing() {
        val counter = MutableStateFlow(5)

        assertFailsWith<IllegalStateException> { counter.updateAndReturn<Int, Unit> { error("rejected") } }

        assertEquals(5, counter.value)
    }
}
