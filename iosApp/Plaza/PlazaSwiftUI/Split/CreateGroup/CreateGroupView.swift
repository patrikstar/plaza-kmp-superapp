import PlazaDesignSystem
import Shared
import SwiftUI

typealias CreateGroupModel = KotlinScreenModel<CreateGroupUiState, any CreateGroupIntent, any CreateGroupEffect>

/// Stateful entry of the "New group" sheet — the twin of Compose `CreateGroupRoute`.
struct CreateGroupView: View {
    let route: SplitRouteCreateGroup
    @State private var model: CreateGroupModel?

    var body: some View {
        CreateGroupScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? CreateGroupModel { ViewModels.shared.createGroup(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension CreateGroupUiState {
    static let initial = CreateGroupUiState(
        name: "", nameError: nil, nameMaxLength: 40, currencyCodes: [], selectedCurrencyCode: "", memberNames: [],
        memberNameError: nil, canSave: false
    )
}

/// Stateless rendering — the twin of Compose `CreateGroupScreen`. Text fields keep local text: see `ExpenseFormFields`.
struct CreateGroupScreen: View {
    let state: CreateGroupUiState
    let send: (any CreateGroupIntent) -> Void

    @State private var name = ""
    @State private var memberDraft = ""
    @FocusState private var focusedField: Field?

    private enum Field { case name, member }

    var body: some View {
        SheetScreen(
            title: Text("New group"),
            confirm: Text("Create"),
            canConfirm: state.canSave,
            onCancel: { send(CreateGroupIntentCloseClicked.shared) },
            onConfirm: { send(CreateGroupIntentSaveClicked.shared) }
        ) {
            Form {
                nameSection
                Section {
                    Picker("Currency", selection: Binding(
                        get: { state.selectedCurrencyCode },
                        set: { send(CreateGroupIntentCurrencySelected(code: $0)) }
                    )) {
                        ForEach(state.currencyCodes, id: \.self) { Text(verbatim: $0).tag($0) }
                    }
                }
                .plazaRowBackground()
                membersSection
            }
        }
        // The field clears only when the name was accepted, so a rejected one stays for editing.
        .onChange(of: state.memberNames.count) { old, new in
            if new > old { memberDraft = "" }
        }
        .onAppear { focusedField = .name }
    }

    private var nameSection: some View {
        Section {
            TextField("Group name", text: $name.onSet { send(CreateGroupIntentNameChanged(name: $0)) })
                .textInputAutocapitalization(.sentences)
                .submitLabel(.next)
                .focused($focusedField, equals: .name)
                .onSubmit { focusedField = .member }
        } footer: {
            if let error = state.nameError {
                FieldErrorText(error.message(maxLength: state.nameMaxLength))
            }
        }
        .plazaRowBackground()
    }

    private var membersSection: some View {
        Section {
            // Two members can't have the same name, so the name is a stable identity.
            ForEach(state.memberNames, id: \.self) { member in
                HStack(spacing: PlazaSpacing.sm) {
                    InitialAvatar(name: member)
                    Text(verbatim: member)
                        .plazaTextStyle(.body)
                        .foregroundStyle(Color.plazaTextPrimary)
                        .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
                }
            }
            // Swipe to delete; VoiceOver offers "Delete" as an action of the row.
            .onDelete { offsets in
                for index in offsets { send(CreateGroupIntentMemberRemoved(index: Int32(index))) }
            }
            HStack {
                TextField("Friend’s name", text: $memberDraft)
                    .textInputAutocapitalization(.words)
                    .submitLabel(.done)
                    .focused($focusedField, equals: .member)
                    .onSubmit(addMember)
                Button("Add", action: addMember)
                    .disabled(memberDraft.allSatisfy(\.isWhitespace))
            }
        } header: {
            Text("Members")
        } footer: {
            if let error = state.memberNameError {
                FieldErrorText(error.message(maxLength: state.nameMaxLength))
            } else {
                Text("You are in the group. Add friends now or later.")
            }
        }
        .plazaRowBackground()
    }

    private func addMember() {
        guard !memberDraft.allSatisfy(\.isWhitespace) else { return }
        send(CreateGroupIntentMemberAdded(name: memberDraft))
        // Return closes the keyboard by default; the next friend is the likely next step.
        focusedField = .member
    }
}

#Preview {
    let _ = PlazaFonts.register()
    CreateGroupScreen(
        state: CreateGroupUiState(
            name: "Hiking", nameError: nil, nameMaxLength: 40, currencyCodes: ["UAH", "EUR", "USD"],
            selectedCurrencyCode: "UAH", memberNames: ["Olena", "Taras"], memberNameError: .duplicate, canSave: true
        ),
        send: { _ in }
    )
}
