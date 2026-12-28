package io.github.patrikstar.plaza.feature.settings.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsTab
import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructor is `internal`. `CurrentProfile`, `AppLockState`,
 * `OpenAppLock` and `OpenPasswordChange` come from the app graph.
 */
public val settingsPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }`.
    single { SettingsTab } bind AppTab::class
    viewModel<SettingsViewModel>()
}
