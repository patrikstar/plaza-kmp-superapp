import Shared
import SwiftUI

/// Split's `Route → View` mapping — the SwiftUI twin of Kotlin `splitEntries()` for Navigation 3.
///
/// SKIE turns the sealed Kotlin `SplitRoute` into an exhaustive Swift enum (`onEnum(of:)`): when a new Split screen
/// is added in Kotlin, this `switch` stops compiling until it gets a view (Compose only finds out at runtime).
/// The `ModalRoute`s among them are presented as sheets by `AppRouter`.
struct SplitDestination: View {
    let route: any SplitRoute

    var body: some View {
        switch onEnum(of: route) {
        case .groups:
            GroupsView()
        case .groupDetails(let details):
            GroupDetailsView(groupId: details.groupId)
        case .expenseForm(let form):
            ExpenseFormView(route: form)
        case .createGroup(let createGroup):
            CreateGroupView(route: createGroup)
        case .memberForm(let form):
            AddMemberView(route: form)
        case .settleUp(let settleUp):
            SettleUpView(route: settleUp)
        case .chooseGroup(let chooseGroup):
            ChooseGroupView(route: chooseGroup)
        case .groupCode(let groupCode):
            GroupCodeView(groupId: groupCode.groupId)
        case .scanCode:
            ScanCodeView()
        case .joinGroup(let joinGroup):
            JoinGroupView(code: joinGroup.code)
        }
    }
}
