import PlazaDesignSystem
import Shared
import SwiftUI

/// The first step: who, from which account, how much. Created when the content is there, so the local texts start with what
/// Kotlin has: a debt from Split fills them in, and coming back from the review keeps them.
struct SendMoneyForm: View {
    let state: SendMoneyUiState
    let send: (any SendMoneyIntent) -> Void

    @State private var name: String
    @State private var account: String
    @State private var amount: String
    @FocusState private var focusedField: Field?

    private enum Field { case name, account, amount }

    init(state: SendMoneyUiState, send: @escaping (any SendMoneyIntent) -> Void) {
        self.state = state
        self.send = send
        _name = State(initialValue: state.name)
        _account = State(initialValue: state.account)
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        Form {
            if !state.recipients.isEmpty { recipients }
            if state.isNewRecipient { newRecipient }
            money
            Section {
                Button("Continue") { send(SendMoneyIntentContinueClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .plazaButtonRow()
            } footer: {
                Text("No real money moves. People in Plaza get it at once; other banks are simulated.")
            }
        }
        .plazaListStyle()
        .onChange(of: state.formError) { _, error in
            if let error { AccessibilityNotification.Announcement(message(for: error)).post() }
        }
    }

    private var recipients: some View {
        Section {
            Picker(selection: Binding(
                get: { state.selectedRecipientId },
                set: { id in
                    if let id {
                        send(SendMoneyIntentRecipientSelected(recipientId: id))
                    } else {
                        send(SendMoneyIntentNewRecipientClicked.shared)
                    }
                }
            )) {
                Text("New recipient").tag(String?.none)
                ForEach(state.recipients, id: \.id) { recipient in
                    Text(verbatim: "\(recipient.name) · \(recipient.account)").tag(String?.some(recipient.id))
                }
            } label: {
                PaymentText.to
            }
        }
        .plazaRowBackground()
    }

    private var newRecipient: some View {
        Section {
            HStack {
                TextField("Recipient’s name", text: $name.onSet { send(SendMoneyIntentNameChanged(name: $0)) })
                    .textInputAutocapitalization(.words)
                    .autocorrectionDisabled()
                    .submitLabel(.next)
                    .focused($focusedField, equals: .name)
                    .onSubmit { focusedField = .account }
                if !state.people.isEmpty { peopleMenu }
            }
            TextField("IBAN or card number", text: $account.onSet { send(SendMoneyIntentAccountChanged(account: $0)) })
                .textInputAutocapitalization(.characters)
                .autocorrectionDisabled()
                .submitLabel(.next)
                .focused($focusedField, equals: .account)
                .onSubmit { focusedField = .amount }
            Toggle("Keep for next time", isOn: Binding(
                get: { state.saveRecipient },
                set: { send(SendMoneyIntentSaveRecipientChanged(save: $0)) }
            ))
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if state.nameError { FieldErrorText(String(localized: "Enter the recipient’s name")) }
                if let error = state.accountError { FieldErrorText(message(for: error)) }
            }
        }
        .plazaRowBackground()
    }

    /// The name of someone from my Split groups; the account number is still typed.
    private var peopleMenu: some View {
        Menu {
            Section("From Split") {
                ForEach(Array(state.people.enumerated()), id: \.offset) { _, person in
                    Button {
                        name = person.name
                        // `onSet` reports only what is typed into the field.
                        send(SendMoneyIntentPersonSelected(name: person.name))
                        focusedField = .account
                    } label: {
                        Text(verbatim: person.name)
                        Text(verbatim: person.groupName)
                    }
                }
            }
        } label: {
            Label("From Split", systemImage: "person.2")
                .labelStyle(.iconOnly)
                .frame(minWidth: 44, minHeight: 32)
        }
    }

    private var money: some View {
        Section {
            AccountPicker(
                title: String(localized: "payment.from", defaultValue: "From"),
                accounts: state.accounts, selectedId: state.fromId
            ) { send(SendMoneyIntentFromSelected(accountId: $0)) }
            if state.isAmountFixed {
                ValueRow(title: Text("Amount"), value: state.fixedAmount ?? "")
            } else {
                AmountField(
                    title: "Amount",
                    text: $amount.onSet { send(SendMoneyIntentAmountChanged(amount: $0)) },
                    currencyCode: state.currencyCode
                )
                    .focused($focusedField, equals: .amount)
            }
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let error = state.amountError { FieldErrorText(error.message) }
                if let error = state.formError { FieldErrorText(message(for: error)) }
                if state.isAmountFixed { Text("The amount of the debt in Split") }
                if let purpose = state.purpose { Text("For: \(purpose)") }
            }
        }
        .plazaRowBackground()
    }

    private func message(for error: AccountInputError) -> String {
        switch error {
        case .required: String(localized: "Enter an IBAN or a card number")
        case .invalid: String(localized: "Not a valid IBAN or card number")
        case .wrongCurrency: String(localized: "This account can’t receive \(state.currencyCode)")
        }
    }

    private func message(for error: SendError) -> String {
        switch error {
        case .insufficientFunds: String(localized: "Not enough money on this account")
        case .noAccountInCurrency: String(localized: "None of your accounts is in \(state.currencyCode)")
        case .recipientNotFound: String(localized: "Nobody in Plaza has this account. Check the number.")
        case .recipientCurrency: String(localized: "The recipient’s account isn’t in \(state.currencyCode)")
        case .sameAccount: String(localized: "The money would go to the account it comes from")
        }
    }
}
