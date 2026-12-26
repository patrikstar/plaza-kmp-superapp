import PlazaDesignSystem
import SwiftUI

/// The frame of a form in a sheet (ADR-018): title, Cancel and the confirm button — twin of Compose `PlazaSheetHeader`.
/// A sheet has no navigation bar of its own, so this brings a `NavigationStack` for it.
struct SheetScreen<Content: View>: View {
    let title: Text
    /// `nil` for a sheet that has its buttons in the form.
    var confirm: Text?
    var canConfirm = true
    let onCancel: () -> Void
    var onConfirm: () -> Void = {}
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
                    if let confirm {
                        ToolbarItem(placement: .confirmationAction) {
                            Button(action: onConfirm) { confirm }
                                .disabled(!canConfirm)
                        }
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
        // The line under the row would start at the currency.
        .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
    }
}

extension View {
    /// A full-width button as a row of a `Form`: it has its own fill and corners, so the row must not add another.
    func plazaButtonRow() -> some View {
        // The list cuts a section's corners rounder than a button's: without the space they would cut into it.
        listRowInsets(EdgeInsets(top: PlazaSpacing.xs, leading: 0, bottom: PlazaSpacing.xs, trailing: 0))
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
    }
}
