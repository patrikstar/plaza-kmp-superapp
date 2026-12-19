package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.ContentConvertException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException

/**
 * Runs an HTTP call and turns any failure into an [Outcome.Failure] with an ADR-009 code, so a repository never
 * lets a Ktor or platform exception reach presentation. `CancellationException` is rethrown.
 */
public suspend fun <T> networkCall(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (cancellation: CancellationException) {
    // HttpRequestTimeoutException is not one (it's an IOException), so a timeout still gets its code below.
    throw cancellation
} catch (exception: Exception) {
    Outcome.Failure(AppError(code = exception.networkErrorCode(), cause = exception))
}

/** The order matters: timeouts and TLS failures are IOExceptions too, and must keep their own code. */
internal fun Throwable.networkErrorCode(): String = when {
    this is HttpRequestTimeoutException || this is ConnectTimeoutException || this is SocketTimeoutException ->
        ClientErrorCodes.TIMEOUT
    isTlsFailure() -> ClientErrorCodes.TLS_FAILURE
    this is ResponseException -> response.status.toErrorCode()
    this is SerializationException || this is ContentConvertException -> ClientErrorCodes.RESPONSE_MALFORMED
    this is IOException -> ClientErrorCodes.NO_CONNECTION
    else -> CommonErrorCodes.UNKNOWN
}

/**
 * Third-party APIs send no ADR-009 codes, so the status is all there is. Our server will send Problem Details with a
 * `code` (M6); parsing them goes here.
 */
private fun HttpStatusCode.toErrorCode(): String = when {
    this == HttpStatusCode.NotFound -> CommonErrorCodes.NOT_FOUND
    this == HttpStatusCode.TooManyRequests -> CommonErrorCodes.RATE_LIMITED
    value >= HttpStatusCode.InternalServerError.value -> CommonErrorCodes.SERVER_UNAVAILABLE
    else -> CommonErrorCodes.UNKNOWN
}

/** TLS failures are platform exceptions: `SSLException` on Android, an NSURLError code on iOS. */
internal expect fun Throwable.isTlsFailure(): Boolean
