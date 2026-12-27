package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.shared.contract.LiveApi
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.io.IOException

/** What the server tells the signed-in user's app by itself ([LiveApi]); every feature listens to the same connection. */
public interface LiveConnection {
    /**
     * Connects unless another feature has already, sends [outgoing], and gives every frame to [onFrame], starting with
     * the connection's first one. Throws when there is no connection, or when it is lost; call again to reconnect. What
     * [onFrame] throws ends only this call.
     */
    public suspend fun listen(outgoing: Flow<String> = emptyFlow(), onFrame: suspend (String) -> Unit)
}

/**
 * Calls [onChange] whenever there may be something new: when the connection opens, then for every [signal]. Throws when it
 * can't be opened, or is lost.
 */
public suspend fun LiveConnection.listenFor(signal: String, onChange: suspend () -> Unit) {
    var isFirst = true
    listen { frame ->
        if (isFirst || frame == signal) onChange()
        isFirst = false
    }
}

/** One WebSocket: returns or throws when it is closed. */
public fun interface LiveSocket {
    public suspend fun open(outgoing: ReceiveChannel<String>, onFrame: suspend (String) -> Unit)
}

/** [LiveApi] as the signed-in user. */
public fun ServerClient.liveSocket(): LiveSocket = LiveSocket { outgoing, onFrame ->
    webSocket(LiveApi.PATH) {
        val sending = launch { for (text in outgoing) send(Frame.Text(text)) }
        for (frame in incoming) (frame as? Frame.Text)?.let { onFrame(it.readText()) }
        sending.cancel()
    }
}

/**
 * Opens [socket] when somebody asks to [listen], and keeps it while the same user is signed in. Only [run] opens and
 * closes it, one at a time, so listeners never make a second one.
 */
public class SharedLiveConnection(
    private val socket: LiveSocket,
    private val currentUser: CurrentUser,
) : LiveConnection {

    /** Compared by identity: every try to connect ends with a new one. */
    private sealed interface State

    private class Closed(val cause: Throwable?) : State

    private class Open(val firstFrame: String, val outgoing: Channel<String>) : State {
        val laterFrames = MutableSharedFlow<String>()
        val end = CompletableDeferred<Unit>()
    }

    private val state = MutableStateFlow<State>(Closed(cause = null))

    /** Somebody wants a connection and there is none. */
    private val wanted = Channel<Unit>(Channel.CONFLATED)

    /** Never returns. */
    public suspend fun run() {
        currentUser.whileSignedIn {
            for (request in wanted) connect()
        }
    }

    private suspend fun connect() {
        val outgoing = Channel<String>()
        var opened: Open? = null
        var cause: Throwable? = null
        try {
            socket.open(outgoing) { frame ->
                val current = opened
                if (current == null) {
                    opened = Open(frame, outgoing).also { state.value = it }
                    // Whoever asked meanwhile has got this one.
                    wanted.tryReceive()
                } else {
                    current.laterFrames.emit(frame)
                }
            }
        } catch (e: CancellationException) {
            // A lost WebSocket cancels what was reading it; a sign-out cancels this too.
            currentCoroutineContext().ensureActive()
            cause = e
        } catch (e: Exception) {
            cause = e
        } finally {
            state.value = Closed(cause)
            opened?.end?.complete(Unit)
        }
    }

    override suspend fun listen(outgoing: Flow<String>, onFrame: suspend (String) -> Unit) {
        val connection = when (val now = connected()) {
            is Open -> now
            is Closed -> throw IOException("Not connected", now.cause)
        }
        coroutineScope {
            val receiving = launch {
                connection.laterFrames
                    .onSubscription { emit(connection.firstFrame) }
                    // A slow listener must not hold up the others.
                    .buffer(Channel.UNLIMITED)
                    .collect { onFrame(it) }
            }
            val sending = launch { outgoing.collect { connection.outgoing.send(it) } }
            connection.end.await()
            receiving.cancel()
            sending.cancel()
        }
        throw IOException("The connection is lost")
    }

    private suspend fun connected(): State {
        val now = state.value
        if (now is Open) return now
        wanted.trySend(Unit)
        return state.first { it !== now }
    }
}
