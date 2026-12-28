import PlazaDesignSystem
import Shared
import SwiftUI

/// Swift owner of the Kotlin `ExpenseFormViewModel` (see `KotlinScreenModel`).
typealias ExpenseFormModel = KotlinScreenModel<ExpenseFormUiState, any ExpenseFormIntent, any ExpenseFormEffect>

/// Stateful entry — the twin of Compose `ExpenseFormRoute`. Presented as a sheet by `RootView` (`SplitRoute.ExpenseForm`
/// is a `ModalRoute`, ADR-018). Cancel and a successful Save close it through the Kotlin Navigator; swipe-down is
/// reported back by AppRouter.
struct ExpenseFormView: View {
    /// `AddExpense` or `EditExpense`: the parameter of the ViewModel.
    let route: any SplitRouteExpenseForm
    // Created lazily in `.task`: SwiftUI may re-create this struct often (see `GroupsView`).
    @State private var model: ExpenseFormModel?

    var body: some View {
        ExpenseFormScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Delete this expense?"),
                isPresented: (model?.overlays ?? .empty).presents(
                    ExpenseFormDialogConfirmDelete.self,
                    onDismiss: { model?.dismiss($0) }
                )
            ) {
                Button("Delete", role: .destructive) { model?.send(ExpenseFormIntentDeleteConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Balances will be recalculated without it.")
            }
            .task {
                let model = model ?? ExpenseFormModel { ViewModels.shared.expenseForm(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension ExpenseFormUiState {
    /// Kotlin default arguments aren't visible from Swift, so the initial state is spelled out once here.
    static let loading = ExpenseFormUiState(
        isLoading: true, isEditing: false, title: "", titleError: nil, titleMaxLength: 60, amount: "", amountError: nil,
        currencyCode: "", members: [], payerId: "", participantsError: nil, splitMode: .equal, splitRemainder: nil,
        canSave: false, bankPayment: nil
    )
}

/// Stateless rendering — the twin of Compose `ExpenseFormScreen`. Previews use it directly.
struct ExpenseFormScreen: View {
    let state: ExpenseFormUiState
    let send: (any ExpenseFormIntent) -> Void

    var body: some View {
        SheetScreen(
            title: state.isEditing ? Text("Edit expense") : Text("Add expense"),
            confirm: Text("Save"),
            canConfirm: state.canSave,
            onCancel: { send(ExpenseFormIntentCloseClicked.shared) },
            onConfirm: { send(ExpenseFormIntentSaveClicked.shared) }
        ) {
            if state.isLoading {
                ExpenseFormFields(state: ExpenseFormPlaceholder.state, send: { _ in })
                    .plazaLoading(accessibilityLabel: Text("Loading group"))
            } else {
                ExpenseFormFields(state: state, send: send)
            }
        }
    }
}

/// Created when the content is there, so the text fields start with the edited expense's values.
///
/// The text fields keep their text in local `@State` and send every change to Kotlin, instead of binding straight to
/// `state.title`: the Kotlin state comes back asynchronously, and a binding that lags behind the keyboard makes
/// `TextField` drop characters or jump the cursor. Kotlin never rewrites the text, so the two can't disagree.
private struct ExpenseFormFields: View {
    let state: ExpenseFormUiState
    let send: (any ExpenseFormIntent) -> Void

    @State private var title: String
    @State private var amount: String
    @FocusState private var focusedField: Field?

    private enum Field { case title, amount }

    init(state: ExpenseFormUiState, send: @escaping (any ExpenseFormIntent) -> Void) {
        self.state = state
        self.send = send
        _title = State(initialValue: state.title)
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        Form {
            titleSection
            amountSection
            payerSection
            splitSection
            if state.isEditing {
                Section {
                    Button("Delete expense", role: .destructive) { send(ExpenseFormIntentDeleteClicked.shared) }
                        .frame(maxWidth: .infinity)
                }
                .plazaRowBackground()
            }
        }
        // Editing usually changes one thing, and a payment of the bank fills everything in: the keyboard would only cover the rest.
        .onAppear { if !state.isEditing, state.bankPayment == nil { focusedField = .title } }
    }

    private var titleSection: some View {
        Section {
            TextField("Title", text: $title.onSet { send(ExpenseFormIntentTitleChanged(title: $0)) })
                .textInputAutocapitalization(.sentences)
                .submitLabel(.next)
                .focused($focusedField, equals: .title)
                .onSubmit { focusedField = .amount }
        } footer: {
            if let error = state.titleError {
                FieldErrorText(error.message(maxLength: state.titleMaxLength))
            }
        }
        .plazaRowBackground()
    }

    private var amountSection: some View {
        Section {
            AmountField(
                title: "Amount",
                text: $amount.onSet { send(ExpenseFormIntentAmountChanged(amount: $0)) },
                currencyCode: state.currencyCode
            )
                .focused($focusedField, equals: .amount)
        } footer: {
            if let error = state.amountError {
                FieldErrorText(error.message)
            } else if let payment = state.bankPayment {
                Text(verbatim: payment.text(groupCurrencyCode: state.currencyCode))
            }
        }
        .plazaRowBackground()
    }

    private var payerSection: some View {
        Section {
            Picker("Paid by", selection: Binding(
                get: { state.payerId },
                set: { send(ExpenseFormIntentPayerSelected(memberId: $0)) }
            )) {
                ForEach(state.members, id: \.id) { member in
                    Text(verbatim: member.displayName).tag(member.id)
                }
            }
        }
        .plazaRowBackground()
    }

    private var splitSection: some View {
        Section {
            // The explicit key: "Split" is also the name of the mini-app, which isn't translated.
            Picker(String(localized: "expense.split", defaultValue: "Split"), selection: Binding(
                get: { state.splitMode },
                set: { send(ExpenseFormIntentSplitModeSelected(mode: $0)) }
            )) {
                ForEach(SplitMode.allCases, id: \.self) { mode in
                    Text(verbatim: mode.label).tag(mode)
                }
            }
            ForEach(state.members, id: \.id) { member in
                ParticipantRow(member: member) {
                    send(ExpenseFormIntentParticipantToggled(memberId: member.id))
                }
                if member.isParticipant, state.splitMode != .equal {
                    SplitValueField(member: member, mode: state.splitMode, currencyCode: state.currencyCode) {
                        send(ExpenseFormIntentSplitValueChanged(memberId: member.id, value: $0))
                    }
                    // A new identity for each mode: switching modes refills every value from the ViewModel.
                    .id("\(member.id)-\(state.splitMode.name)")
                }
            }
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let remainder = state.splitRemainder {
                    Text(verbatim: remainder.message)
                        .foregroundStyle(remainder.isOver ? Color.plazaAmountNegative : Color.plazaStatusWarning)
                }
                if state.participantsError != nil {
                    FieldErrorText(String(localized: "Choose at least one person"))
                }
            }
        }
        .plazaRowBackground()
    }
}

private extension BankPaymentUi {
    func text(groupCurrencyCode: String) -> String {
        switch conversion {
        case .notNeeded: String(localized: "Paid from your account: \(amount)")
        case .todaysRate:
            String(localized: "Paid from your account: \(amount). Converted at today’s rate, you can change the amount.")
        case .noRate:
            String(
                localized: "Paid from your account: \(amount). There is no exchange rate now, so enter the amount in \(groupCurrencyCode)."
            )
        }
    }
}

/// The whole row is one button; VoiceOver reads "Olena, ₴ 75,00, selected" via the `.isSelected` trait.
private struct ParticipantRow: View {
    let member: ParticipantItem
    let onToggle: () -> Void

    private var share: String? { member.isParticipant ? member.share : nil }

    var body: some View {
        Button(action: onToggle) {
            HStack(spacing: PlazaSpacing.sm) {
                InitialAvatar(name: member.displayName)
                Text(verbatim: member.displayName)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
                Spacer()
                if let share {
                    Text(verbatim: share)
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
                Image(systemName: member.isParticipant ? "checkmark.circle.fill" : "circle")
                    .foregroundStyle(member.isParticipant ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                    .imageScale(.large)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: [member.displayName, share].compactMap(\.self).joined(separator: ", ")))
        .accessibilityAddTraits(member.isParticipant ? [.isButton, .isSelected] : .isButton)
    }
}

/// What the participant pays, in the unit of the split mode.
private struct SplitValueField: View {
    let member: ParticipantItem
    let mode: SplitMode
    let onValueChange: (String) -> Void
    private let suffix: String?

    @State private var value: String

    init(member: ParticipantItem, mode: SplitMode, currencyCode: String, onValueChange: @escaping (String) -> Void) {
        self.member = member
        self.mode = mode
        self.onValueChange = onValueChange
        suffix = switch mode {
        case .exact: currencyCode
        case .percent: "%"
        case .equal, .shares: nil
        }
        _value = State(initialValue: member.value)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            HStack {
                TextField(mode.valueLabel, text: $value.onSet(onValueChange))
                    .keyboardType(mode == .shares ? .numberPad : .decimalPad)
                    .accessibilityLabel(Text(verbatim: "\(member.displayName), \(mode.valueLabel)"))
                if let suffix {
                    Text(verbatim: suffix)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            }
            if let error = member.valueError {
                FieldErrorText(error.message)
                    .plazaTextStyle(.caption)
            }
        }
        // Lines the field up with the name, after the avatar.
        .padding(.leading, 32 + PlazaSpacing.sm)
    }
}

private extension ParticipantItem {
    var displayName: String { isMe ? String(localized: "You") : name }
}

private extension SplitMode {
    var label: String {
        switch self {
        case .equal: String(localized: "Equally")
        case .exact: String(localized: "Exact amounts")
        case .shares: String(localized: "Shares")
        case .percent: String(localized: "expense.split.percent", defaultValue: "Percent")
        }
    }

    var valueLabel: String {
        switch self {
        case .equal, .exact: String(localized: "Amount")
        case .shares: String(localized: "Shares")
        case .percent: String(localized: "expense.split.percentValue", defaultValue: "Percent")
        }
    }
}

private extension SplitRemainder {
    var message: String {
        switch onEnum(of: self) {
        case .amount(let left):
            left.isOver
                ? String(localized: "\(left.amount) over the total")
                : String(localized: "\(left.amount) left to assign")
        case .percent(let left):
            left.isOver
                ? String(localized: "\(left.percent + "%") over 100%")
                : String(localized: "\(left.percent + "%") left to assign")
        }
    }
}

private extension SplitValueError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter a value")
        case .invalidFormat: String(localized: "Enter a number")
        case .outOfRange: String(localized: "Out of range")
        }
    }
}

private extension TitleError {
    func message(maxLength: Int32) -> String {
        switch self {
        case .required: String(localized: "Enter a title")
        case .tooLong: String(localized: "Use at most \(Int(maxLength)) characters")
        }
    }
}

private func participant(
    _ id: String,
    _ name: String,
    isMe: Bool = false,
    isParticipant: Bool = true,
    value: String = "",
    share: String? = nil
) -> ParticipantItem {
    ParticipantItem(
        id: id, name: name, isMe: isMe, isParticipant: isParticipant, value: value, valueError: nil, share: share
    )
}

private enum ExpenseFormPlaceholder {
    static let state = ExpenseFormUiState(
        isLoading: false, isEditing: false, title: "", titleError: nil, titleMaxLength: 60, amount: "",
        amountError: nil, currencyCode: "UAH", members: (1...4).map { participant("m\($0)", "Member") },
        payerId: "m1", participantsError: nil, splitMode: .equal, splitRemainder: nil, canSave: false, bankPayment: nil
    )
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

#Preview("Shares, editing") {
    let _ = PlazaFonts.register()
    ExpenseFormScreen(
        state: ExpenseFormUiState(
            isLoading: false, isEditing: true, title: "Wine tasting", titleError: nil, titleMaxLength: 60,
            amount: "900", amountError: nil, currencyCode: "UAH",
            members: [
                participant("me", "Dmytro", isMe: true, value: "1", share: "₴ 300,00"),
                participant("olena", "Olena", value: "2", share: "₴ 600,00"),
                participant("taras", "Taras", isParticipant: false),
            ],
            payerId: "olena", participantsError: nil, splitMode: .shares, splitRemainder: nil, canSave: true, bankPayment: nil
        ),
        send: { _ in }
    )
}

#Preview("Errors") {
    let _ = PlazaFonts.register()
    ExpenseFormScreen(
        state: ExpenseFormUiState(
            isLoading: false, isEditing: false, title: "", titleError: .required, titleMaxLength: 60,
            amount: "12,345", amountError: .tooManyFractionDigits, currencyCode: "UAH",
            members: [
                participant("me", "Dmytro", isMe: true, isParticipant: false),
                participant("olena", "Olena", isParticipant: false),
            ],
            payerId: "me", participantsError: .noneSelected, splitMode: .equal, splitRemainder: nil, canSave: false, bankPayment: nil
        ),
        send: { _ in }
    )
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    ExpenseFormScreen(state: .loading, send: { _ in })
}
