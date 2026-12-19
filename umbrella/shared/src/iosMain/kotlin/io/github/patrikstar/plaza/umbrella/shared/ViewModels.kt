package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.split.presentation.expenseform.ExpenseFormViewModel
import io.github.patrikstar.plaza.feature.split.presentation.addmember.AddMemberViewModel
import io.github.patrikstar.plaza.feature.split.presentation.creategroup.CreateGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.parameter.parametersOf

/**
 * Typed ViewModel factories for Swift (ADR-007): `ViewModels.shared.groups(store: store)`.
 * Swift gets a concrete type per screen and never sees Koin, generics or KClass.
 */
object ViewModels : KoinComponent {
    fun groups(store: ScreenViewModelStore): GroupsViewModel = store.getOrCreate { get<GroupsViewModel>() }

    /** Runtime parameter → `@InjectedParam groupId` of the ViewModel. */
    fun groupDetails(store: ScreenViewModelStore, groupId: String): GroupDetailsViewModel =
        store.getOrCreate(key = groupId) { get<GroupDetailsViewModel> { parametersOf(groupId) } }

    /** The route (`AddExpense` or `EditExpense`) → `@InjectedParam route` of the ViewModel. */
    fun expenseForm(store: ScreenViewModelStore, route: SplitRoute.ExpenseForm): ExpenseFormViewModel =
        store.getOrCreate(key = route.toString()) { get<ExpenseFormViewModel> { parametersOf(route) } }

    fun createGroup(store: ScreenViewModelStore): CreateGroupViewModel = store.getOrCreate { get<CreateGroupViewModel>() }

    /** Runtime parameter → `@InjectedParam groupId` of the ViewModel. */
    fun addMember(store: ScreenViewModelStore, groupId: String): AddMemberViewModel =
        store.getOrCreate(key = groupId) { get<AddMemberViewModel> { parametersOf(groupId) } }

    /** The route → `@InjectedParam route` of the ViewModel. */
    fun settleUp(store: ScreenViewModelStore, route: SplitRoute.SettleUp): SettleUpViewModel =
        store.getOrCreate(key = route.toString()) { get<SettleUpViewModel> { parametersOf(route) } }
}

/**
 * The app-wide [Navigator] for the SwiftUI router (`Navigation.shared.navigator()`).
 * A single instance (Koin `single`): the router and every ViewModel see the same back stack.
 */
object Navigation : KoinComponent {
    fun navigator(): Navigator = get()
}
