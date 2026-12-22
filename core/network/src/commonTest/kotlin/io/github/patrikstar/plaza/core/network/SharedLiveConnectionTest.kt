package io.github.patrikstar.plaza.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SharedLiveConnectionTest {

    private val user = MutableStateFlow<String?>("me")
    private val frames = mutableListOf<Channel<String>>()
    private val sent = mutableListOf<String>()
    private var refuses = false
    private val connection = SharedLiveConnection(
        socket = { outgoing, onFrame ->
            if (refuses) throw IOException("No server")
            val incoming = Channel<String>(Channel.UNLIMITED).also { frames += it }
            coroutineScope {
                val sending = launch { for (text in outgoing) sent += text }
                for (frame in incoming) onFrame(frame)
                sending.cancel()
            }
        },
        currentUser = object : CurrentUser {
            override val id = user
        },
    )

    /** Answers with what ended it. */
    private fun TestScope.listener(onFrame: (String) -> Unit) = backgroundScope.async {
        assertFails { connection.listen { onFrame(it) } }
    }

    @Test
    fun everyListenerHearsEverythingThroughOneConnection() = runTest {
        backgroundScope.launch { connection.run() }
        val first = mutableListOf<String>()
        val late = mutableListOf<String>()
        listener { first += it }
        runCurrent()
        frames.single().send("connected")
        runCurrent()
        frames.single().send("a")
        runCurrent()

        listener { late += it }
        runCurrent()
        frames.single().send("b")
        runCurrent()

        assertEquals(listOf("connected", "a", "b"), first)
        // What came before is found by asking the server, which the first frame is the sign for.
        assertEquals(listOf("connected", "b"), late)
    }

    @Test
    fun aLostConnectionEndsEveryListenerAndTheNextOneConnectsAgain() = runTest {
        backgroundScope.launch { connection.run() }
        val listeners = List(2) { listener { } }
        runCurrent()
        frames.single().send("connected")
        runCurrent()

        frames.single().close()
        listeners.forEach { assertIs<IOException>(it.await()) }
        val heard = mutableListOf<String>()
        listener { heard += it }
        runCurrent()
        frames.last().send("connected")
        runCurrent()

        assertEquals(2, frames.size)
        assertEquals(listOf("connected"), heard)
    }

    @Test
    fun withoutAServerListeningFailsAndCanBeTriedAgain() = runTest {
        backgroundScope.launch { connection.run() }
        refuses = true

        repeat(2) { assertFailsWith<IOException> { connection.listen { } } }

        refuses = false
        val heard = mutableListOf<String>()
        listener { heard += it }
        runCurrent()
        frames.last().send("connected")
        runCurrent()
        assertEquals(listOf("connected"), heard)
    }

    @Test
    fun aListenerThatFailsLeavesTheOthersConnected() = runTest {
        backgroundScope.launch { connection.run() }
        val heard = mutableListOf<String>()
        listener { heard += it }
        val failing = listener { error("The database is busy") }
        runCurrent()
        frames.single().send("connected")

        assertIs<IllegalStateException>(failing.await())
        frames.single().send("a")
        runCurrent()

        assertEquals(listOf("connected", "a"), heard)
    }

    @Test
    fun whatIsSentGoesOut() = runTest {
        backgroundScope.launch { connection.run() }
        backgroundScope.launch { connection.listen(flowOf("typing")) { } }
        runCurrent()
        frames.single().send("connected")
        runCurrent()

        assertEquals(listOf("typing"), sent)
    }

    @Test
    fun aSignOutClosesTheConnection() = runTest {
        backgroundScope.launch { connection.run() }
        val listener = listener { }
        runCurrent()
        frames.single().send("connected")
        runCurrent()

        user.value = null
        runCurrent()

        assertIs<IOException>(listener.await())
        val waiting = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { connection.listen { } }
        runCurrent()
        assertTrue(waiting.isActive)
        assertEquals(1, frames.size)
    }
}
