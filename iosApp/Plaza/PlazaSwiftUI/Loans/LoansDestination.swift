import Shared
import SwiftUI

/// Loans' `Route → View` mapping, exhaustive like `SplitDestination`.
struct LoansDestination: View {
    let route: any LoansRoute

    var body: some View {
        switch onEnum(of: route) {
        case .apply:
            ApplyForLoanView()
        case .application(let application):
            LoanApplicationView(route: application)
        case .loan(let loan):
            LoanView(route: loan)
        }
    }
}
