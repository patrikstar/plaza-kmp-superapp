import Shared
import SwiftUI

/// Exchange rates' `Route → View` mapping, exhaustive like `SplitDestination`.
struct RatesDestination: View {
    let route: any RatesRoute

    var body: some View {
        switch onEnum(of: route) {
        case .rates:
            RatesView()
        case .pickBase:
            BasePickerView()
        }
    }
}
