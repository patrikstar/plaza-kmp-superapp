package io.github.patrikstar.plaza.core.common.error

/**
 * An error identified by a stable, namespaced code (ADR-009), e.g. `client.network.no_connection`.
 * Implemented by exceptions and error types of the data layer; presentation maps codes to messages.
 */
public interface CodedError {
    public val code: String
}

/** Client-only codes (ADR-009): network conditions detected on the device, never sent by the server. */
public object ClientErrorCodes {
    public const val NO_CONNECTION: String = "client.network.no_connection"
    public const val TIMEOUT: String = "client.network.timeout"
    public const val TLS_FAILURE: String = "client.network.tls_failure"
    public const val RESPONSE_MALFORMED: String = "client.response.malformed"
}

/**
 * Common codes from the ADR-009 catalog that the client needs before `shared/contract` exists.
 * They move there (same values) when the first server contract is added.
 */
public object CommonErrorCodes {
    /** Anything without a known code: the UI shows the general error. */
    public const val UNKNOWN: String = "common.unknown"

    /** The requested resource doesn't exist (deleted elsewhere, stale link). */
    public const val NOT_FOUND: String = "common.resource.not_found"

    /** Maintenance or overload (HTTP 5xx). */
    public const val SERVER_UNAVAILABLE: String = "common.server.unavailable"

    /** Too many requests (HTTP 429). */
    public const val RATE_LIMITED: String = "common.request.rate_limited"
}
