package io.github.patrikstar.plaza.core.common.state

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Like `MutableStateFlow.update`, but [transform] also returns a result, taken from the attempt that won.
 *
 * A lock-free compare-and-set loop: [transform] may run more than once when another write gets in between, so it
 * must be pure (no I/O, no randomness, no writes elsewhere). If it throws, nothing is written and the exception
 * propagates.
 */
public inline fun <S, R> MutableStateFlow<S>.updateAndReturn(transform: (S) -> Pair<S, R>): R {
    while (true) {
        val old = value
        val (new, result) = transform(old)
        if (compareAndSet(old, new)) return result
    }
}
