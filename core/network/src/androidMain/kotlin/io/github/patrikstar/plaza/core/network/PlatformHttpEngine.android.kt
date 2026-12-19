package io.github.patrikstar.plaza.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import javax.net.ssl.SSLException

public actual fun platformHttpEngine(): HttpClientEngine = OkHttp.create()

internal actual fun Throwable.isTlsFailure(): Boolean = this is SSLException
