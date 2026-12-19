package io.github.patrikstar.plaza.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSURLErrorDomain

public actual fun platformHttpEngine(): HttpClientEngine = Darwin.create()

/** NSURLSession reports TLS problems as NSURLErrorDomain codes -1200 ... -1206 (secure connection failed etc.). */
internal actual fun Throwable.isTlsFailure(): Boolean {
    val error = (this as? DarwinHttpRequestException)?.origin ?: return false
    return error.domain == NSURLErrorDomain && error.code in NS_URL_TLS_ERROR_CODES
}

private val NS_URL_TLS_ERROR_CODES = -1206L..-1200L
