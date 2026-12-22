package io.github.patrikstar.plaza.shared.contract

/** Error codes any endpoint may answer with (the ADR-009 catalog). A released code is never renamed. */
public object ApiErrorCodes {
    public const val UNKNOWN: String = "common.unknown"
    public const val SERVER_UNAVAILABLE: String = "common.server.unavailable"

    /** The request can't be read: broken JSON, a missing property, a wrong content type. */
    public const val REQUEST_MALFORMED: String = "common.request.malformed"

    /** See [ProblemDetails.fieldErrors]. */
    public const val VALIDATION_FAILED: String = "common.request.validation_failed"
    public const val RATE_LIMITED: String = "common.request.rate_limited"
    public const val NOT_FOUND: String = "common.resource.not_found"
    public const val VERSION_CONFLICT: String = "common.resource.version_conflict"
}

/** Codes of [FieldError]. */
public object ValidationCodes {
    public const val REQUIRED: String = "validation.required"
    public const val TOO_SHORT: String = "validation.too_short"
    public const val TOO_LONG: String = "validation.too_long"
    public const val INVALID_FORMAT: String = "validation.invalid_format"
}
