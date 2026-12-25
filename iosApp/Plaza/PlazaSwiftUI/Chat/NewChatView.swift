import PlazaDesignSystem
import Shared
import SwiftUI

typealias NewChatModel = KotlinScreenModel<NewChatUiState, any NewChatIntent, any NewChatEffect>

/// The "New chat" sheet: a person by their email, or one of my contacts — the twin of Compose `NewChatRoute`.
struct NewChatView: View {
    @State private var model: NewChatModel?

    var body: some View {
        NewChatScreen(
            state: model?.state ?? NewChatUiState(isLoading: true, email: "", emailError: nil, contacts: []),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? NewChatModel { ViewModels.shared.doNewChat(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct NewChatScreen: View {
    let state: NewChatUiState
    let send: (any NewChatIntent) -> Void

    @State private var email = ""
    @FocusState private var isEmailFocused: Bool

    var body: some View {
        NavigationStack {
            List {
                addPerson
                contacts
            }
            .plazaListStyle()
            .plazaScreen(title: Text("New chat"), isCompact: true)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { send(NewChatIntentCancelClicked.shared) }
                }
            }
        }
    }

    @ViewBuilder
    private var addPerson: some View {
        Section {
            TextField("Email of a person with Plaza", text: $email.onSet { send(NewChatIntentEmailChanged(email: $0)) })
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .focused($isEmailFocused)
                .submitLabel(.go)
                .onSubmit(add)
        } footer: {
            if let error = state.emailError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
        Section {
            Button("Add and write", action: add)
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .plazaButtonRow()
        }
    }

    @ViewBuilder
    private var contacts: some View {
        if state.isLoading {
            ProgressView("Loading the people you can write to")
                .frame(maxWidth: .infinity)
                .plazaButtonRow()
        } else {
            Section {
                ForEach(state.contacts, id: \.id) { contact in
                    Button { send(NewChatIntentContactClicked(id: contact.id)) } label: {
                        PlazaListRow(title: Text(verbatim: contact.name), subtitle: Text(verbatim: contact.email ?? "")) {
                            InitialAvatar(name: contact.name)
                        } trailing: {
                            EmptyView()
                        }
                    }
                }
            } header: {
                if !state.contacts.isEmpty { Text("Your contacts") }
            } footer: {
                if state.contacts.isEmpty { Text("Nobody here yet. Add the first person by their email.") }
            }
            .plazaRowBackground()
        }
    }

    private func add() {
        isEmailFocused = false
        send(NewChatIntentAddClicked.shared)
    }
}

private extension PersonEmailError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter an email")
        case .invalidFormat: String(localized: "This doesn’t look like an email address")
        case .noAccount: String(localized: "Nobody has a Plaza account with this email")
        case .me: String(localized: "This is your own email")
        }
    }
}
