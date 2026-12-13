package io.github.patrikstar.plaza.feature.split.presentation.di

import io.github.patrikstar.plaza.feature.split.presentation.addexpense.AddExpenseViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Split ViewModels. Declared in this module because their constructors are `internal` — only code compiled
 * together with them may call them, and the plugin generates that call here.
 * Dependencies (GroupRepository, MoneyFormatter, Navigator) come from other modules and are checked at the entry point;
 * `@InjectedParam` constructor parameters (groupId of GroupDetailsViewModel and AddExpenseViewModel) are passed by the caller.
 */
public val splitPresentationModule: Module = module {
    viewModel<GroupsViewModel>()
    viewModel<GroupDetailsViewModel>()
    viewModel<AddExpenseViewModel>()
}
