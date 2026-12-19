package io.github.patrikstar.plaza.feature.home.presentation.di

import io.github.patrikstar.plaza.feature.home.presentation.home.HomeViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructor is `internal`. `List<MiniApp>` resolves to `getAll()`. */
public val homePresentationModule: Module = module {
    viewModel<HomeViewModel>()
}
