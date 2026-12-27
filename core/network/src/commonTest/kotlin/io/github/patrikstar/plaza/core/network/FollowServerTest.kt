package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class FollowServerTest {

    private val done = Outcome.Success(Unit)

    @Test
    fun aRequestComesFirstAndThenOneForEverySignal() = runTest {
        val calls = mutableListOf<String>()
        backgroundScope.launch {
            followServer(
                listen = { onChange ->
                    calls += "listen"
                    onChange()
                    awaitCancellation()
                },
                beforeListening = { done.also { calls += "before" } },
                refresh = { done.also { calls += "refresh" } },
            )
        }
        runCurrent()

        assertEquals(listOf("refresh", "before", "listen", "refresh"), calls)
    }

    @Test
    fun aFailedRequestIsTriedAgainAfterAPause() = runTest {
        var requests = 0
        var isListening = false
        backgroundScope.launch {
            followServer(
                listen = {
                    isListening = true
                    awaitCancellation()
                },
                refresh = {
                    if (++requests == 1) Outcome.Failure(AppError(CommonErrorCodes.SERVER_UNAVAILABLE)) else done
                },
            )
        }
        runCurrent()
        assertEquals(1 to false, requests to isListening)

        advanceTimeBy(MIN_RETRY_DELAY)
        runCurrent()

        assertEquals(2 to true, requests to isListening)
    }

    @Test
    fun theFirstFrameAndTheSignalMeanAChange() = runTest {
        val connection = object : LiveConnection {
            override suspend fun listen(outgoing: Flow<String>, onFrame: suspend (String) -> Unit) =
                listOf("connected", "other", "mine", "connected").forEach { onFrame(it) }
        }
        var changes = 0

        connection.listenFor("mine") { changes++ }

        assertEquals(2, changes)
    }

    @Test
    fun workRunsForWhoeverIsSignedInAndStopsAtASignOut() = runTest {
        val user = MutableStateFlow<String?>(null)
        val currentUser = object : CurrentUser {
            override val id = user
        }
        val log = mutableListOf<String>()
        backgroundScope.launch {
            currentUser.whileSignedIn { userId ->
                log += "$userId in"
                try {
                    awaitCancellation()
                } finally {
                    log += "$userId out"
                }
            }
        }

        listOf("a", null, "b").forEach {
            user.value = it
            runCurrent()
        }

        assertEquals(listOf("a in", "a out", "b in"), log)
    }
}
