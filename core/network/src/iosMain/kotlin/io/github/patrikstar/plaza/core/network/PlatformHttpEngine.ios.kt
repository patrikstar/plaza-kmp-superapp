package io.github.patrikstar.plaza.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSURLErrorDomain

public actual fun platformHttpEngine(): HttpClientEngine = Darwin.create()

/** NSURLSession reports TLS problems as NSURLErrorDomain codes -1200 ... -1206 (secure connection failed etc.). */
internal actual fun Throwable.isTlsFailure(): Boolean = urlErrorCode() in NS_URL_TLS_ERROR_CODES

internal actual fun Throwable.isNoInternet(): Boolean = urlErrorCode() in NS_URL_NO_INTERNET_ERROR_CODES

private fun Throwable.urlErrorCode(): Long? =
    (this as? DarwinHttpRequestException)?.origin?.takeIf { it.domain == NSURLErrorDomain }?.code

private val NS_URL_TLS_ERROR_CODES = (-1206L..-1200L).toSet()

/** Not connected to the internet, roaming is off, a phone call blocks data, mobile data isn't allowed. */
private val NS_URL_NO_INTERNET_ERROR_CODES = setOf(-1009L, -1018L, -1019L, -1020L)
