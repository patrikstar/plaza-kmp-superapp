package io.github.patrikstar.plaza.shared.contract

import kotlinx.serialization.Serializable

/**
 * Every error response of the server: RFC 9457 Problem Details with our extensions (ADR-009).
 *
 * @property title for developers and logs, never shown to users.
 * @property code what happened, stable across versions; the app picks its text by it.
 * @property fieldErrors what is wrong with the request's fields, for [ApiErrorCodes.VALIDATION_FAILED].
 * @property traceId finds this request in the server's log.
 */
@Serializable
public data class ProblemDetails(
    val type: String,
    val title: String,
    val status: Int,
    val code: String,
    val fieldErrors: List<FieldError> = emptyList(),
    val traceId: String? = null,
)

/** @property field the name of the request's property. */
@Serializable
public data class FieldError(val field: String, val code: String)
