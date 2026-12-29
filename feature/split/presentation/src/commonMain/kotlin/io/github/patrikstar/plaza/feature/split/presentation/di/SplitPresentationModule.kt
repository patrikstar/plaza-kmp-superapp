package io.github.patrikstar.plaza.feature.split.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.JoinGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.ScanCodeViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitBadge
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitMiniApp
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. */
public val splitPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { SplitMiniApp } bind MiniApp::class
    single<SplitBadge>() bind MiniAppBadge::class
    viewModel<GroupsViewModel>()
    viewModel<GroupDetailsViewModel>()
    viewModel<ExpenseFormViewModel>()
    viewModel<CreateGroupViewModel>()
    viewModel<ChooseGroupViewModel>()
    viewModel<AddMemberViewModel>()
    viewModel<GroupCodeViewModel>()
    viewModel<ScanCodeViewModel>()
    viewModel<JoinGroupViewModel>()
    viewModel<SettleUpViewModel>()
}
