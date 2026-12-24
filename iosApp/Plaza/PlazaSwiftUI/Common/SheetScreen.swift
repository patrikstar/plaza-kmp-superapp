import PlazaDesignSystem
import SwiftUI

/// The frame of a form in a sheet (ADR-018): title, Cancel and the confirm button — twin of Compose `PlazaSheetHeader`.
/// A sheet has no navigation bar of its own, so this brings a `NavigationStack` for it.
struct SheetScreen<Content: View>: View {
    let title: Text
    let confirm: Text
    var canConfirm = true
    let onCancel: () -> Void
    let onConfirm: () -> Void
    @ViewBuilder let content: Content

    var body: some View {
        NavigationStack {
            content
                .plazaListStyle()
                .background(Color.plazaBgCanvas.ignoresSafeArea())
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel", action: onCancel)
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(action: onConfirm) { confirm }
                            .disabled(!canConfirm)
                    }
                }
        }
    }
}

/// The error under a form field, in a `Section` footer.
struct FieldErrorText: View {
    private let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(verbatim: text)
            .foregroundStyle(Color.plazaAmountNegative)
    }
}

/// A money field with the currency code at its end. `text` is the caller's local state (see `ExpenseFormFields`).
struct AmountField: View {
    let title: LocalizedStringKey
    @Binding var text: String
    let currencyCode: String

    var body: some View {
        HStack {
            TextField(title, text: $text)
                .keyboardType(.decimalPad)
            Text(verbatim: currencyCode)
                .foregroundStyle(Color.plazaTextSecondary)
        }
    }
}
