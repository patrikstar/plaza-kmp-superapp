package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.http.HttpStatusCode
import java.util.UUID

/** An id of a request; 400 when it isn't a UUID. */
fun uuid(value: String): UUID = parseUuid(value)
    ?: throw ApiException(HttpStatusCode.BadRequest, ApiErrorCodes.REQUEST_MALFORMED, "'$value' is not a UUID")

/** What is wrong with one line of [text]; `null` when nothing. */
fun textError(text: String, maxLength: Int): String? = when {
    text.isEmpty() -> ValidationCodes.REQUIRED
    text.length > maxLength -> ValidationCodes.TOO_LONG
    text.any(Char::isISOControl) -> ValidationCodes.INVALID_FORMAT
    else -> null
}

fun conflict(code: String, title: String): ApiException = ApiException(HttpStatusCode.Conflict, code, title)

fun refused(code: String, title: String): ApiException = ApiException(HttpStatusCode.UnprocessableEntity, code, title)
