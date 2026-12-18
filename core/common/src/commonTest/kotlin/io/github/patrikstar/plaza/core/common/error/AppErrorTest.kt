package io.github.patrikstar.plaza.core.common.error

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AppErrorTest {

    @Test
    fun errorsWithSameCodeAreEqualWhateverTheCause() {
        val first = AppError.from(IllegalStateException("a"))
        val second = AppError.from(IllegalStateException("b"))

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
    }

    @Test
    fun errorsWithDifferentCodesAreNotEqual() {
        assertNotEquals(AppError(ClientErrorCodes.TIMEOUT), AppError(CommonErrorCodes.UNKNOWN))
    }

    @Test
    fun causeIsKeptForLogs() {
        val cause = IllegalStateException("boom")

        assertEquals(cause, AppError.from(cause).cause)
    }
}
