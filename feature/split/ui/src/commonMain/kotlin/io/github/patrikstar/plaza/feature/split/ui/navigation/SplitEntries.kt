package io.github.patrikstar.plaza.feature.split.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.addmember.AddMemberRoute
import io.github.patrikstar.plaza.feature.split.ui.choosegroup.ChooseGroupRoute
import io.github.patrikstar.plaza.feature.split.ui.creategroup.CreateGroupRoute
import io.github.patrikstar.plaza.feature.split.ui.details.GroupDetailsRoute
import io.github.patrikstar.plaza.feature.split.ui.expenseform.ExpenseFormRoute
import io.github.patrikstar.plaza.feature.split.ui.groups.GroupsRoute
import io.github.patrikstar.plaza.feature.split.ui.joincode.GroupCodeRoute
import io.github.patrikstar.plaza.feature.split.ui.joincode.JoinGroupRoute
import io.github.patrikstar.plaza.feature.split.ui.joincode.ScanCodeRoute
import io.github.patrikstar.plaza.feature.split.ui.settleup.SettleUpRoute

/** Every `SplitRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.splitEntries() {
    entry<SplitRoute.Groups> { GroupsRoute() }
    entry<SplitRoute.GroupDetails> { route -> GroupDetailsRoute(groupId = route.groupId) }
    entry<SplitRoute.AddExpense> { route -> ExpenseFormRoute(route) }
    entry<SplitRoute.EditExpense> { route -> ExpenseFormRoute(route) }
    entry<SplitRoute.CreateGroup> { route -> CreateGroupRoute(route) }
    entry<SplitRoute.ChooseGroup> { route -> ChooseGroupRoute(route) }
    entry<SplitRoute.AddMember> { route -> AddMemberRoute(route) }
    entry<SplitRoute.InviteMember> { route -> AddMemberRoute(route) }
    entry<SplitRoute.GroupCode> { route -> GroupCodeRoute(groupId = route.groupId) }
    entry<SplitRoute.ScanCode> { ScanCodeRoute() }
    entry<SplitRoute.JoinGroup> { route -> JoinGroupRoute(code = route.code) }
    entry<SplitRoute.SettleUp> { route -> SettleUpRoute(route) }
}
