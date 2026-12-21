package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.callid.callId
import io.ktor.server.plugins.statuspages.StatusPagesConfig
import io.ktor.server.response.respondText
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

/** Every failure leaves the server as Problem Details (ADR-009), whoever noticed it: a service, Ktor, or nobody. */
fun StatusPagesConfig.problemDetails() {
    exception<ApiException> { call, exception ->
        if (exception.status.value >=
            HttpStatusCode.InternalServerError.value
        ) {
            logger.error("Request failed", exception)
        }
        call.respondProblem(exception)
    }
    exception<BadRequestException> { call, _ -> call.respondProblem(malformed(HttpStatusCode.BadRequest)) }
    exception<ContentTransformationException> { call, _ ->
        call.respondProblem(malformed(HttpStatusCode.UnsupportedMediaType))
    }
    exception<Throwable> { call, exception ->
        logger.error("Unexpected error", exception)
        call.respondProblem(
            ApiException(HttpStatusCode.InternalServerError, ApiErrorCodes.UNKNOWN, "Unexpected error"),
        )
    }
    status(HttpStatusCode.NotFound) { call, _ -> call.respondProblem(notFound("This address")) }
    status(HttpStatusCode.MethodNotAllowed, HttpStatusCode.UnsupportedMediaType) { call, status ->
        call.respondProblem(malformed(status))
    }
    status(HttpStatusCode.TooManyRequests) { call, status ->
        call.respondProblem(ApiException(status, ApiErrorCodes.RATE_LIMITED, "Too many requests"))
    }
}

suspend fun ApplicationCall.respondProblem(problem: ApiException) {
    val body = ProblemDetails(
        type = "https://plaza.local/errors/${problem.code}",
        title = problem.title,
        status = problem.status.value,
        code = problem.code,
        fieldErrors = problem.fieldErrors,
        traceId = callId,
    )
    respondText(Json.encodeToString(body), ContentType.Application.ProblemJson, problem.status)
}

private fun malformed(status: HttpStatusCode) =
    ApiException(status, ApiErrorCodes.REQUEST_MALFORMED, "The request can't be read")

private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.Problems")
