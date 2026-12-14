package io.github.patrikstar.plaza.core.common.error

/**
 * The one error type of an [io.github.patrikstar.plaza.core.common.outcome.Outcome] (ADR-009): an ADR-009 [code]
 * the UI maps to a message, plus the original [cause] for logs. Never shown to users as text.
 */
public data class AppError(
    override val code: String,
    val cause: Throwable? = null,
) : CodedError {

    public companion object {
        /** [CodedError] exceptions keep their code; anything else is [CommonErrorCodes.UNKNOWN]. */
        public fun from(throwable: Throwable): AppError =
            AppError(code = (throwable as? CodedError)?.code ?: CommonErrorCodes.UNKNOWN, cause = throwable)
    }
}
