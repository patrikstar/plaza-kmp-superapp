package io.github.patrikstar.plaza.core.common.usecase

import kotlinx.coroutines.flow.Flow

/**
 * A one-shot operation with business logic (ADR-003: no pass-through use cases — call the repository directly when
 * there is nothing to add). `Unit` as [P] when there are no parameters.
 *
 * An operation that can fail returns `Outcome<T>` as [R] (ADR-009), built with `outcomeOf { }`: errors are values
 * with a code, not exceptions or callbacks. Implementations must let `CancellationException` through
 * (`outcomeOf` does).
 */
public fun interface SuspendUseCase<in P, out R> {
    public suspend operator fun invoke(params: P): R
}

/** A stream with business logic, e.g. balances combined from several repositories. `Unit` as [P] for no params. */
public fun interface FlowUseCase<in P, out R> {
    public operator fun invoke(params: P): Flow<R>
}

/** `useCase()` instead of `useCase(Unit)`. */
public suspend operator fun <R> SuspendUseCase<Unit, R>.invoke(): R = invoke(Unit)

/** `useCase()` instead of `useCase(Unit)`. */
public operator fun <R> FlowUseCase<Unit, R>.invoke(): Flow<R> = invoke(Unit)
