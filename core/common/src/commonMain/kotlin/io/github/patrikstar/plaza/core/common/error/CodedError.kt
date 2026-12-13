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
