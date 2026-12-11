package io.github.patrikstar.plaza.umbrella.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * The ViewModelStore of ONE SwiftUI screen — what an Activity / NavBackStackEntry is on Android.
 *
 * Why it's needed: `ViewModel.clear()` is internal to AndroidX, so Swift can't end a ViewModel's life directly.
 * A ViewModel created through a store is cleared when the store is cleared: `onCleared()` runs and
 * `viewModelScope` is cancelled (repository collection stops). The Swift wrapper calls [clear] in `deinit`.
 */
class ScreenViewModelStore {

    @PublishedApi
    internal val store: ViewModelStore = ViewModelStore()

    /** Returns the ViewModel of type [VM] from this store, creating it on first access. Kotlin-only (reified). */
    internal inline fun <reified VM : ViewModel> getOrCreate(noinline create: () -> VM): VM =
        ViewModelProvider.create(store, viewModelFactory { initializer { create() } })[VM::class]

    /** Clears every ViewModel of this screen. Call exactly when the screen is gone. */
    fun clear() {
        store.clear()
    }
}
