package io.github.patrikstar.plaza.core.network

import android.system.ErrnoException
import android.system.OsConstants
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.time.toJavaDuration

public actual fun platformHttpEngine(): HttpClientEngine = OkHttp.create {
    config { pingInterval(WEB_SOCKET_PING_INTERVAL.toJavaDuration()) }
}

internal actual fun Throwable.isTlsFailure(): Boolean = this is SSLException

/** Offline, no name resolves; an address without a name (a server on the local network) has no route instead. */
internal actual fun Throwable.isNoInternet(): Boolean = generateSequence(this) { it.cause }.any { cause ->
    cause is UnknownHostException || (cause is ErrnoException && cause.errno == OsConstants.ENETUNREACH)
}
