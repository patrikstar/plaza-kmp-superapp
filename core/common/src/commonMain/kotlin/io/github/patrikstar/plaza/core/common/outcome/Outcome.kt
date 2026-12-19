package io.github.patrikstar.plaza.core.common.outcome

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CodedError
import kotlin.coroutines.cancellation.CancellationException

/**
 * The result of an operation that can fail (ADR-009): repositories and use cases return it instead of throwing.
 * The error is always an [AppError] with an ADR-009 code, so callers never inspect exception types.
 *
 * Not `kotlin.Result`: its error is an untyped Throwable, it exports poorly to Swift, and `runCatching` swallows
 * `CancellationException`. Create one with [outcomeOf], which never does.
 */
public sealed class Outcome<out T> {
    public data class Success<out T>(val value: T) : Outcome<T>()
    public data class Failure(val error: AppError) : Outcome<Nothing>()
}

/**
 * Runs [block] and wraps its result. An `Exception` becomes [Outcome.Failure] with its code
 * ([AppError.from]); `CancellationException` is rethrown, so cancellation is never reported as an error.
 * Errors (`OutOfMemoryError`, …) are not caught.
 */
public inline fun <T> outcomeOf(block: () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (exception: Exception) {
    Outcome.Failure(AppError.from(exception))
}

public inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

public inline fun <T, R> Outcome<T>.flatMap(transform: (T) -> Outcome<R>): Outcome<R> = when (this) {
    is Outcome.Success -> transform(value)
    is Outcome.Failure -> this
}

public inline fun <T> Outcome<T>.onSuccess(action: (T) -> Unit): Outcome<T> {
    if (this is Outcome.Success) action(value)
    return this
}

public inline fun <T> Outcome<T>.onError(action: (AppError) -> Unit): Outcome<T> {
    if (this is Outcome.Failure) action(error)
    return this
}

public fun <T> Outcome<T>.getOrNull(): T? = (this as? Outcome.Success)?.value

/**
 * The value, or throws an [AppErrorException] carrying the failure's code. For building a `Flow` that a screen
 * observes from a one-shot [Outcome] call: the flow fails, and `AppError.from` gets the same code back.
 */
public fun <T> Outcome<T>.getOrThrow(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> throw AppErrorException(error)
}

/** An [AppError] as an exception; keeps its code ([CodedError]) and original cause. */
public class AppErrorException(public val error: AppError) :
    Exception(error.code, error.cause),
    CodedError {
    override val code: String get() = error.code
}
