import PlazaDesignSystem
import Shared
import SwiftUI

/// Under the slider: the savings and loans I have, then the ways to more of them (ADR-055).
struct ProductsSection: View {
    let state: OverviewUiState
    let send: (any OverviewIntent) -> Void

    var body: some View {
        if !rows.isEmpty {
            VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                Text("Savings and loans")
                    .plazaTextStyle(.label)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .accessibilityAddTraits(.isHeader)
                PlazaRowGroup(rows, id: \.id) { row in
                    Button { send(row.intent) } label: { ProductRow(row: row) }
                        .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, PlazaSpacing.md)
        }
    }

    private var rows: [Product] {
        var rows = state.savings.map { Product($0) } + state.loans.map { Product($0) }
            + state.loanApplications.map { Product($0) }
        if state.canOpenSavings {
            rows.append(Product(
                id: "open-savings", title: String(localized: "Open a savings account"),
                subtitle: String(localized: "Interest every month, your money any time"), symbol: "+",
                intent: OverviewIntentOpenSavingsClicked.shared
            ))
        }
        if state.canGetLoan {
            rows.append(Product(
                id: "get-loan", title: String(localized: "Get a loan"),
                subtitle: String(localized: "An answer in seconds, money on your account"), symbol: "+",
                intent: OverviewIntentGetLoanClicked.shared
            ))
        }
        return rows
    }
}

private struct Product {
    let id: String
    let title: String
    let subtitle: String
    let symbol: String
    var amount: String?
    var isOverdue = false
    let intent: any OverviewIntent
}

private extension Product {
    init(_ item: SavingsItem) {
        self.init(
            id: item.accountId, title: item.name, subtitle: String(localized: "\(item.rate) a year"),
            symbol: String(item.name.prefix(1)).uppercased(), amount: item.balance,
            intent: OverviewIntentSavingsClicked(accountId: item.accountId)
        )
    }

    /// The state in words, never color alone (ADR-010).
    init(_ item: LoanItem) {
        let subtitle = switch item.status {
        case .onSchedule: String(localized: "\(item.due) on \(item.on.shortText)")
        case .dueToday: String(localized: "\(item.due) is due today")
        case .overdue: String(localized: "\(item.due) is overdue")
        }
        self.init(
            id: item.id, title: String(localized: "Loan"), subtitle: subtitle, symbol: "%", amount: item.owed,
            isOverdue: item.status == .overdue, intent: OverviewIntentLoanClicked(id: item.id)
        )
    }

    init(_ item: LoanApplicationItem) {
        self.init(
            id: item.id, title: String(localized: "Loan application"),
            subtitle: item.isOffer
                ? String(localized: "The bank offers less: take a look") : String(localized: "The bank is deciding"),
            symbol: "%", amount: item.amount, intent: OverviewIntentLoanApplicationClicked(id: item.id)
        )
    }
}

private struct ProductRow: View {
    let row: Product

    var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            TintTile(symbol: row.symbol, tint: row.symbol == "+" ? .indigo : .of(row.title))
            VStack(alignment: .leading, spacing: 0) {
                Text(verbatim: row.title)
                    .plazaTextStyle(.rowTitle)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: row.subtitle)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            if let amount = row.amount {
                AmountText(amount, direction: row.isOverdue ? .negative : .neutral, accessibilityLabel: amount)
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}
