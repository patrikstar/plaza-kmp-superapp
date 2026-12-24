import PlazaDesignSystem
import Shared
import SwiftUI

/// Which of my accounts, as a menu in its row: "Main · ₴ 1 250,00". Twin of Compose `AccountChips`.
struct AccountPicker: View {
    let title: String
    let accounts: [AccountOption]
    let selectedId: String?
    let onSelect: (String) -> Void

    var body: some View {
        Picker(title, selection: Binding(get: { selectedId }, set: { if let id = $0 { onSelect(id) } })) {
            // A selection without a row of its own would be an invalid picker.
            if selectedId == nil { Text(verbatim: "").tag(String?.none) }
            ForEach(accounts, id: \.id) { account in
                Text(verbatim: "\(account.name) · \(account.balance)").tag(String?.some(account.id))
            }
        }
    }
}
