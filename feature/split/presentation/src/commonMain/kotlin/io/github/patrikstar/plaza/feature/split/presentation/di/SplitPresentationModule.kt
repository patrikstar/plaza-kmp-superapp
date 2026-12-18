package io.github.patrikstar.plaza.feature.split.presentation.di

import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. */
public val splitPresentationModule: Module = module {
    viewModel<GroupsViewModel>()
    viewModel<GroupDetailsViewModel>()
    viewModel<ExpenseFormViewModel>()
    viewModel<CreateGroupViewModel>()
    viewModel<AddMemberViewModel>()
    viewModel<SettleUpViewModel>()
}
