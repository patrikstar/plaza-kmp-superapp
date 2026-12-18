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

    /**
     * Returns the ViewModel of type [VM] from this store, creating it on first access. Kotlin-only (reified).
     *
     * ViewModels are keyed by class + [key], like `viewModel(key = ...)` on Android: pass the runtime parameter
     * (e.g. a group id) so two ViewModels of one class with different parameters never share an instance.
     */
    internal inline fun <reified VM : ViewModel> getOrCreate(key: String? = null, noinline create: () -> VM): VM {
        val provider = ViewModelProvider.create(store, viewModelFactory { initializer { create() } })
        return if (key == null) provider[VM::class] else provider["${VM::class.qualifiedName}:$key", VM::class]
    }

    /** Clears every ViewModel of this screen. Call exactly when the screen is gone. */
    fun clear() {
        store.clear()
    }
}
