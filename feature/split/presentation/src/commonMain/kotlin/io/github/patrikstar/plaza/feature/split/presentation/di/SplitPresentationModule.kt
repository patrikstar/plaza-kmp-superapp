package io.github.patrikstar.plaza.feature.split.presentation.di

import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Split ViewModels. Declared in this module because their constructors are `internal` — only code compiled
 * together with them may call them, and the plugin generates that call here.
 * Dependencies (GroupRepository, MoneyFormatter) come from other modules and are checked at the entry point.
 */
public val splitPresentationModule: Module = module {
    viewModel<GroupsViewModel>()
}
