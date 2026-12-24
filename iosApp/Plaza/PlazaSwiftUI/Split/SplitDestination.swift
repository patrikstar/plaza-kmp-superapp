import Shared
import SwiftUI

/// Split's `Route → View` mapping — the SwiftUI twin of Kotlin `splitEntries()` for Navigation 3.
///
/// SKIE turns the sealed Kotlin `SplitRoute` into an exhaustive Swift enum (`onEnum(of:)`): when a new Split screen
/// is added in Kotlin, this `switch` stops compiling until it gets a view (Compose only finds out at runtime).
struct SplitDestination: View {
    let route: any SplitRoute

    var body: some View {
        switch onEnum(of: route) {
        case .groups:
            GroupsView()
        case .groupDetails(let details):
            GroupDetailsView(groupId: details.groupId)
        case .expenseForm(let form):
            // A ModalRoute: AppRouter presents it as a sheet, the view brings its own NavigationStack for the bar.
            ExpenseFormView(route: form)
        case .createGroup, .addMember, .settleUp:
            // On Android only for now (ROADMAP, "SwiftUI catch-up"); nothing in SwiftUI opens them yet.
            ContentUnavailableView("Not on iOS yet", systemImage: "hammer")
        }
    }
}
