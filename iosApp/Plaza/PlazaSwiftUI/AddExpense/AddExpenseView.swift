import PlazaDesignSystem
import Shared
import SwiftUI

/// Swift owner of the Kotlin `AddExpenseViewModel` (see `KotlinScreenModel`).
typealias AddExpenseModel = KotlinScreenModel<AddExpenseUiState, any AddExpenseIntent, any AddExpenseEffect>

/// Stateful entry — the twin of Compose `AddExpenseRoute`. Presented as a sheet by `RootView` (`SplitRoute.AddExpense`
/// is a `ModalRoute`, ADR-018). Cancel and a successful Save close it through the Kotlin Navigator; swipe-down is
/// reported back by AppRouter.
struct AddExpenseView: View {
    let groupId: String
    // Created lazily in `.task`: SwiftUI may re-create this struct often (see `GroupsView`).
    @State private var model: AddExpenseModel?

    var body: some View {
        // A sheet has no navigation bar of its own: this NavigationStack gives it the title and Cancel / Save.
        NavigationStack {
            AddExpenseScreen(state: model?.state ?? .loading, send: { model?.send($0) })
        }
        .plazaOverlays(model?.overlays ?? .empty, onDismiss: { model?.dismiss($0) })
        .task {
            let model = model ?? AddExpenseModel { ViewModels.shared.addExpense(store: $0, groupId: groupId) }
            self.model = model
            await model.observe()
        }
    }
}

private extension AddExpenseUiState {
    /// Kotlin default arguments aren't visible from Swift, so the initial state is spelled out once here.
    static let loading = AddExpenseUiState(
        isLoading: true, isNotFound: false, title: "", titleError: nil, titleMaxLength: 60, amount: "", amountError: nil,
        currencyCode: "", members: [], payerId: "", participantsError: nil, canSave: false
    )
}

/// Stateless rendering — the twin of Compose `AddExpenseScreen`. Previews use it directly.
///
/// The text fields keep their text in local `@State` and send every change to Kotlin, instead of binding straight to
/// `state.title`: the Kotlin state comes back asynchronously, and a binding that lags behind the keyboard makes
/// `TextField` drop characters or jump the cursor. Kotlin never rewrites the text, so the two can't disagree.
struct AddExpenseScreen: View {
    let state: AddExpenseUiState
    let send: (any AddExpenseIntent) -> Void

    @State private var title = ""
    @State private var amount = ""
    @FocusState private var focusedField: Field?

    private enum Field { case title, amount }

    var body: some View {
        content
            .navigationTitle(Text("Add expense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { send(AddExpenseIntentCloseClicked.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { send(AddExpenseIntentSaveClicked.shared) }
                        .disabled(!state.canSave)
                }
            }
            .onChange(of: title) { _, newValue in send(AddExpenseIntentTitleChanged(title: newValue)) }
            .onChange(of: amount) { _, newValue in send(AddExpenseIntentAmountChanged(amount: newValue)) }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            form(AddExpensePlaceholder.state)
                .plazaLoading(accessibilityLabel: Text("Loading group"))
        } else if state.isNotFound {
            ContentUnavailableView(
                "Group not found",
                systemImage: "person.3.sequence",
                description: Text("It may have been deleted on another device.")
            )
        } else {
            form(state)
                .onAppear { focusedField = .title }
        }
    }

    private func form(_ state: AddExpenseUiState) -> some View {
        Form {
            Section {
                TextField("Title", text: $title)
                    .textInputAutocapitalization(.sentences)
                    .submitLabel(.next)
                    .focused($focusedField, equals: .title)
                    .onSubmit { focusedField = .amount }
            } footer: {
                if let error = state.titleError {
                    ErrorText(error.message(maxLength: state.titleMaxLength))
                }
            }
            .plazaRowBackground()

            Section {
                HStack {
                    TextField("Amount", text: $amount)
                        .keyboardType(.decimalPad)
                        .focused($focusedField, equals: .amount)
                    Text(verbatim: state.currencyCode)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            } footer: {
                if let error = state.amountError {
                    ErrorText(error.message)
                }
            }
            .plazaRowBackground()

            Section {
                Picker("Paid by", selection: Binding(
                    get: { state.payerId },
                    set: { send(AddExpenseIntentPayerSelected(memberId: $0)) }
                )) {
                    ForEach(state.members, id: \.id) { member in
                        Text(verbatim: member.displayName).tag(member.id)
                    }
                }
            }
            .plazaRowBackground()

            Section {
                ForEach(state.members, id: \.id) { member in
                    ParticipantRow(member: member) {
                        send(AddExpenseIntentParticipantToggled(memberId: member.id))
                    }
                }
            } header: {
                Text("Split equally between")
            } footer: {
                if state.participantsError != nil {
                    ErrorText(String(localized: "Choose at least one person"))
                }
            }
            .plazaRowBackground()
        }
        .plazaListStyle()
        .background(Color.plazaBgCanvas.ignoresSafeArea())
    }
}

/// The whole row is one button; VoiceOver reads "Olena, selected" via the `.isSelected` trait.
private struct ParticipantRow: View {
    let member: ParticipantItem
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack(spacing: PlazaSpacing.sm) {
                InitialAvatar(name: member.displayName)
                Text(verbatim: member.displayName)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                Spacer()
                Image(systemName: member.isParticipant ? "checkmark.circle.fill" : "circle")
                    .foregroundStyle(member.isParticipant ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                    .imageScale(.large)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: member.displayName))
        .accessibilityAddTraits(member.isParticipant ? .isSelected : [])
    }
}

private struct ErrorText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(verbatim: text)
            .foregroundStyle(Color.plazaAmountNegative)
    }
}

private extension ParticipantItem {
    var displayName: String { isMe ? String(localized: "You") : name }
}

private extension TitleError {
    func message(maxLength: Int32) -> String {
        switch self {
        case .required: String(localized: "Enter a title")
        case .tooLong: String(localized: "Use at most \(Int(maxLength)) characters")
        }
    }
}

private extension AmountInputError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter an amount")
        case .invalidFormat: String(localized: "Enter a number, e.g. 12,50")
        case .tooManyFractionDigits: String(localized: "Too many digits after the decimal separator")
        case .notPositive: String(localized: "The amount must be greater than zero")
        case .tooLarge: String(localized: "The amount is too large")
        }
    }
}

private enum AddExpensePlaceholder {
    static let state = AddExpenseUiState(
        isLoading: false, isNotFound: false, title: "", titleError: nil, titleMaxLength: 60, amount: "",
        amountError: nil, currencyCode: "UAH",
        members: (1...4).map { ParticipantItem(id: "m\($0)", name: "Member", isMe: false, isParticipant: true) },
        payerId: "m1", participantsError: nil, canSave: false
    )
}

// MARK: - Previews (stateless screen with hand-made Kotlin state; no Koin, no ViewModel)

private let previewState = AddExpenseUiState(
    isLoading: false, isNotFound: false, title: "", titleError: nil, titleMaxLength: 60, amount: "",
    amountError: nil, currencyCode: "UAH",
    members: [
        ParticipantItem(id: "me", name: "Dmytro", isMe: true, isParticipant: true),
        ParticipantItem(id: "andrii", name: "Andrii", isMe: false, isParticipant: true),
        ParticipantItem(id: "olena", name: "Olena", isMe: false, isParticipant: false),
        ParticipantItem(id: "taras", name: "Taras", isMe: false, isParticipant: true),
    ],
    payerId: "me", participantsError: nil, canSave: false
)

#Preview("Form") {
    let _ = PlazaFonts.register()
    NavigationStack { AddExpenseScreen(state: previewState, send: { _ in }) }
}

#Preview("Errors") {
    let _ = PlazaFonts.register()
    NavigationStack {
        AddExpenseScreen(
            state: AddExpenseUiState(
                isLoading: false, isNotFound: false, title: "", titleError: .required, titleMaxLength: 60,
                amount: "12,345", amountError: .tooManyFractionDigits, currencyCode: "UAH",
                members: previewState.members.map {
                    ParticipantItem(id: $0.id, name: $0.name, isMe: $0.isMe, isParticipant: false)
                },
                payerId: "me", participantsError: .noneSelected, canSave: false
            ),
            send: { _ in }
        )
    }
}

#Preview("Loading") {
    let _ = PlazaFonts.register()
    NavigationStack { AddExpenseScreen(state: .loading, send: { _ in }) }
}
