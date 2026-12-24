import Shared
import SwiftUI

/// Banking's `Route → View` mapping, exhaustive like `SplitDestination`.
struct BankingDestination: View {
    let route: any BankingRoute

    var body: some View {
        switch onEnum(of: route) {
        case .overview:
            OverviewView()
        }
    }
}
