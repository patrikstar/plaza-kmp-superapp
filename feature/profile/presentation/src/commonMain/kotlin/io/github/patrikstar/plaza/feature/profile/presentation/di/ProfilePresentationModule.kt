package io.github.patrikstar.plaza.feature.profile.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileViewModel
import io.github.patrikstar.plaza.feature.profile.presentation.editprofile.EditProfileViewModel
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileTab
import io.github.patrikstar.plaza.feature.profile.presentation.profile.ProfileViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. `IdentityState` is bound by the app graph,
 * which knows the other features.
 */
public val profilePresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }`.
    single { ProfileTab } bind AppTab::class
    viewModel<ProfileViewModel>()
    viewModel<EditProfileViewModel>()
    viewModel<DeleteProfileViewModel>()
}
