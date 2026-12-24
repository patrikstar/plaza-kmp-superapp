import Shared
import SwiftUI

/// The app lock's `Route → View` mapping, exhaustive like `SplitDestination`. The lock itself is not a route: `AppLockWindow`.
struct AppLockDestination: View {
    let route: any AppLockRoute

    var body: some View {
        switch onEnum(of: route) {
        case .offer:
            LockOfferView()
        case .settings:
            LockSettingsView()
        case .enterPin(let enterPin):
            EnterPinView(goal: enterPin.goal)
        }
    }
}
