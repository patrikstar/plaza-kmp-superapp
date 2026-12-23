package io.github.patrikstar.plaza.feature.applock.data

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A DataStore without a file, for tests about everything but the file (that one is [SessionStorageTest]). */
internal class InMemoryDataStore<T>(initial: T) : DataStore<T> {
    private val state = MutableStateFlow(initial)

    override val data: Flow<T> = state

    // Tests write from one coroutine: no need for DataStore's serialized writes.
    override suspend fun updateData(
        transform: suspend (t: T) -> T,
    ): T = transform(state.value).also { state.value = it }
}
