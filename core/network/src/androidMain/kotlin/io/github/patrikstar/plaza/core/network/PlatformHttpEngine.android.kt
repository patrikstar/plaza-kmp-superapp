package io.github.patrikstar.plaza.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import javax.net.ssl.SSLException
import kotlin.time.toJavaDuration

public actual fun platformHttpEngine(): HttpClientEngine = OkHttp.create {
    config { pingInterval(WEB_SOCKET_PING_INTERVAL.toJavaDuration()) }
}

internal actual fun Throwable.isTlsFailure(): Boolean = this is SSLException
