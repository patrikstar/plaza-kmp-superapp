import PlazaDesignSystem
import Shared
import SwiftUI

/// How much to send or to ask for.
struct MoneySheet: ViewModifier {
    let form: MoneyForm?
    let send: (any ConversationIntent) -> Void

    func body(content: Content) -> some View {
        content.sheet(item: Binding(
            get: { form.map(OpenForm.init) },
            set: { if $0 == nil, form != nil { send(ConversationIntentMoneyFormDismissed.shared) } }
        )) { open in
            MoneyFormView(form: open.form, send: send)
                .presentationDetents([.medium, .large])
        }
    }

    /// One and the same sheet for as long as it is open, whatever is typed.
    private struct OpenForm: Identifiable {
        let form: MoneyForm
        let id = 0
    }
}

private struct MoneyFormView: View {
    let form: MoneyForm
    let send: (any ConversationIntent) -> Void

    @State private var amount: String
    @FocusState private var isAmountFocused: Bool

    init(form: MoneyForm, send: @escaping (any ConversationIntent) -> Void) {
        self.form = form
        self.send = send
        _amount = State(initialValue: form.amount)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    AmountField(
                        title: "Amount",
                        text: $amount.onSet { send(ConversationIntentMoneyAmountChanged(text: $0)) },
                        currencyCode: form.currencyCode
                    )
                        .focused($isAmountFocused)
                    Picker("Currency", selection: Binding(
                        get: { form.currencyCode },
                        set: { send(ConversationIntentMoneyCurrencySelected(code: $0)) }
                    )) {
                        ForEach(form.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
                    }
                    .pickerStyle(.segmented)
                } footer: {
                    if let error = form.error {
                        FieldErrorText(error.message)
                    } else {
                        Text("You send money in Banking. The other person sees a request here.")
                    }
                }
                .plazaRowBackground()
                Section {
                    HStack(spacing: PlazaSpacing.sm) {
                        Button("Ask for it") { send(ConversationIntentRequestMoneyClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                        Button("Send") { send(ConversationIntentSendMoneyClicked.shared) }
                            .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    }
                    .plazaButtonRow()
                }
            }
            .plazaListStyle()
            .plazaScreen(title: Text("Money"), isCompact: true)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { send(ConversationIntentMoneyFormDismissed.shared) }
                }
            }
        }
        .onAppear { isAmountFocused = true }
    }
}
