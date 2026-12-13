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
        }
    }
}
