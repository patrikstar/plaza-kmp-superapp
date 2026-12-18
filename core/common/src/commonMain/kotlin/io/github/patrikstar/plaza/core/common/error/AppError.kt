package io.github.patrikstar.plaza.core.common.error

/**
 * The one error type of an [io.github.patrikstar.plaza.core.common.outcome.Outcome] (ADR-009): an ADR-009 [code]
 * the UI maps to a message, plus the original [cause] for logs. Never shown to users as text.
 *
 * Equality is by [code] only: [cause] is for logs, and exceptions compare by identity, so two failures with the
 * same code must be equal when an [AppError] sits in UI state (no spurious recompositions, stable tests).
 */
public class AppError(
    override val code: String,
    public val cause: Throwable? = null,
) : CodedError {

    override fun equals(other: Any?): Boolean = other is AppError && other.code == code

    override fun hashCode(): Int = code.hashCode()

    override fun toString(): String = "AppError(code=$code, cause=$cause)"

    public companion object {
        /** [CodedError] exceptions keep their code; anything else is [CommonErrorCodes.UNKNOWN]. */
        public fun from(throwable: Throwable): AppError =
            AppError(code = (throwable as? CodedError)?.code ?: CommonErrorCodes.UNKNOWN, cause = throwable)
    }
}
