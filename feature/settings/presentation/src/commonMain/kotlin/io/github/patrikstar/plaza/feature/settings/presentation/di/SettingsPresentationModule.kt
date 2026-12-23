package io.github.patrikstar.plaza.feature.settings.presentation.di

import io.github.patrikstar.plaza.feature.settings.presentation.settings.SettingsViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructor is `internal`. `CurrentAccount`, `SignOut`, `OpenDeleteAccount` and `OpenAppLock` come
 * from the app graph.
 */
public val settingsPresentationModule: Module = module {
    viewModel<SettingsViewModel>()
}
