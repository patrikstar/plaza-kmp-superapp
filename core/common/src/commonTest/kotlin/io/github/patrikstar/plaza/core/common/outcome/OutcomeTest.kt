package io.github.patrikstar.plaza.core.common.outcome

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class OutcomeTest {

    private class NoConnection : Exception("offline"), CodedError {
        override val code: String = ClientErrorCodes.NO_CONNECTION
    }

    @Test
    fun valueBecomesSuccess() {
        assertEquals(Outcome.Success(42), outcomeOf { 42 })
    }

    @Test
    fun codedExceptionKeepsItsCode() {
        val exception = NoConnection()

        val outcome = outcomeOf { throw exception }

        val failure = assertIs<Outcome.Failure>(outcome)
        assertEquals(ClientErrorCodes.NO_CONNECTION, failure.error.code)
        assertSame(exception, failure.error.cause)
    }

    @Test
    fun otherExceptionIsUnknown() {
        val outcome = outcomeOf { error("boom") }

        assertEquals(CommonErrorCodes.UNKNOWN, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun cancellationIsRethrownNotWrapped() {
        assertFailsWith<CancellationException> {
            outcomeOf { throw CancellationException("cancelled") }
        }
    }

    @Test
    fun mapTransformsSuccessOnly() {
        val failure = Outcome.Failure(AppError(CommonErrorCodes.UNKNOWN))

        assertEquals(Outcome.Success(4), Outcome.Success(2).map { it * 2 })
        assertSame(failure, (failure as Outcome<Int>).map { it * 2 })
    }

    @Test
    fun flatMapChainsOnSuccessOnly() {
        val notFound = Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))

        assertEquals(Outcome.Success("2"), Outcome.Success(2).flatMap { Outcome.Success(it.toString()) })
        assertSame(notFound, Outcome.Success(2).flatMap { notFound })
    }

    @Test
    fun onSuccessAndOnErrorRunTheMatchingBranch() {
        val calls = mutableListOf<String>()

        Outcome.Success(1).onSuccess { calls += "success $it" }.onError { calls += "error" }
        Outcome.Failure(AppError("x.y.z")).onSuccess { calls += "success" }.onError { calls += "error ${it.code}" }

        assertEquals(listOf("success 1", "error x.y.z"), calls)
    }

    @Test
    fun getOrNull() {
        assertEquals(1, Outcome.Success(1).getOrNull())
        assertNull(Outcome.Failure(AppError("x.y.z")).getOrNull())
    }

    @Test
    fun getOrThrowKeepsTheCodeForAppErrorFrom() {
        val cause = IllegalStateException("offline")
        val thrown = assertFailsWith<AppErrorException> {
            Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION, cause)).getOrThrow()
        }

        assertEquals(1, Outcome.Success(1).getOrThrow())
        assertEquals(ClientErrorCodes.NO_CONNECTION, AppError.from(thrown).code)
        assertSame(cause, thrown.cause)
    }
}
