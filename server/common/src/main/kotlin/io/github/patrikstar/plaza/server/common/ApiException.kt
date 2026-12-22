package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.ktor.http.HttpStatusCode

/**
 * Ends a request with an error response. A service throws it; [problemDetails] turns it into the response.
 *
 * @param title for developers and logs, never shown to users.
 */
class ApiException(
    val status: HttpStatusCode,
    val code: String,
    val title: String,
    val fieldErrors: List<FieldError> = emptyList(),
    cause: Throwable? = null,
) : Exception("$code: $title", cause)

fun validationFailed(fieldErrors: List<FieldError>): ApiException = ApiException(
    status = HttpStatusCode.UnprocessableEntity,
    code = ApiErrorCodes.VALIDATION_FAILED,
    title = "Some fields are not valid",
    fieldErrors = fieldErrors,
)

fun notFound(what: String): ApiException =
    ApiException(HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND, "$what doesn't exist")
