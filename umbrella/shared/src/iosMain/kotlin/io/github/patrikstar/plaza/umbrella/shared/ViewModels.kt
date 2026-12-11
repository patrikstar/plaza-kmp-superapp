package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Typed ViewModel factories for Swift (ADR-007): `ViewModels.shared.groups(store: store)`.
 * Swift gets a concrete type per screen and never sees Koin, generics or KClass.
 */
object ViewModels : KoinComponent {
    fun groups(store: ScreenViewModelStore): GroupsViewModel = store.getOrCreate { get<GroupsViewModel>() }
}
