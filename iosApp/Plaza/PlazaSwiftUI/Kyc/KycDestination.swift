import Shared
import SwiftUI

/// The identity check's `Route → View` mapping, exhaustive like `SplitDestination`.
struct KycDestination: View {
    let route: any KycRoute

    var body: some View {
        switch onEnum(of: route) {
        case .status:
            KycStatusView()
        case .form:
            KycFormView()
        }
    }
}
