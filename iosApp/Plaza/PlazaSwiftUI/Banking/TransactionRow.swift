import PlazaDesignSystem
import Shared
import SwiftUI

/// Money in is green with a plus, money out keeps the text color with a minus: never color alone (ADR-010).
struct TransactionRow: View {
    let transaction: HistoryItemTransaction
    let subtitle: String

    var body: some View {
        PlazaListRow(title: Text(verbatim: transaction.title), subtitle: Text(verbatim: subtitle)) {
            TintTile(name: transaction.title)
        } trailing: {
            AmountText(
                transaction.amount,
                direction: transaction.isIncoming ? .positive : .neutral,
                accessibilityLabel: transaction.amount
            )
        }
        .accessibilityElement(children: .combine)
    }
}
