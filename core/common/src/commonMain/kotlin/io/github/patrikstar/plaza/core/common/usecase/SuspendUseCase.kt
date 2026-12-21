package io.github.patrikstar.plaza.core.common.usecase

/**
 * A one-shot operation with business logic (ADR-003: no pass-through use cases — call the repository directly when
 * there is nothing to add).
 *
 * An operation that can fail returns `Outcome<T>` as [R] (ADR-009), built with `outcomeOf { }`: errors are values
 * with a code, not exceptions or callbacks. Implementations must let `CancellationException` through
 * (`outcomeOf` does).
 */
public fun interface SuspendUseCase<in P, out R> {
    public suspend operator fun invoke(params: P): R
}
