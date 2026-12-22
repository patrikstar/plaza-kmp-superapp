package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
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

/**
 * The order matters: timeouts, TLS failures and a missing network are IOExceptions too, and must keep their own code.
 * Any other I/O failure means that the device is online, but the server didn't answer.
 */
internal suspend fun Throwable.networkErrorCode(): String = when {
    this is HttpRequestTimeoutException || this is ConnectTimeoutException || this is SocketTimeoutException ->
        ClientErrorCodes.TIMEOUT
    isTlsFailure() -> ClientErrorCodes.TLS_FAILURE
    this is ResponseException -> response.problemCode() ?: response.status.toErrorCode()
    this is SerializationException || this is ContentConvertException -> ClientErrorCodes.RESPONSE_MALFORMED
    isNoInternet() -> ClientErrorCodes.NO_CONNECTION
    this is IOException -> CommonErrorCodes.SERVER_UNAVAILABLE
    else -> CommonErrorCodes.UNKNOWN
}

/** The code in our server's Problem Details; `null` when the answer isn't one (a third-party API, a proxy). */
private suspend fun HttpResponse.problemCode(): String? {
    if (contentType()?.match(ContentType.Application.ProblemJson) != true) return null
    return try {
        PlazaJson.decodeFromString<ProblemDetails>(bodyAsText()).code
    } catch (_: SerializationException) {
        null
    } catch (_: IOException) {
        null
    }
}

/** For answers without an ADR-009 code: the status is all there is. */
private fun HttpStatusCode.toErrorCode(): String = when {
    this == HttpStatusCode.NotFound -> CommonErrorCodes.NOT_FOUND
    this == HttpStatusCode.TooManyRequests -> CommonErrorCodes.RATE_LIMITED
    value >= HttpStatusCode.InternalServerError.value -> CommonErrorCodes.SERVER_UNAVAILABLE
    else -> CommonErrorCodes.UNKNOWN
}

/** TLS failures are platform exceptions: `SSLException` on Android, an NSURLError code on iOS. */
internal expect fun Throwable.isTlsFailure(): Boolean

/** The device itself has no way to the internet; a server that is down or refuses the connection doesn't count. */
internal expect fun Throwable.isNoInternet(): Boolean
