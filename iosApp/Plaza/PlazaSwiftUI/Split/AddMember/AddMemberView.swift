import PlazaDesignSystem
import Shared
import SwiftUI

typealias AddMemberModel = KotlinScreenModel<AddMemberUiState, any AddMemberIntent, any AddMemberEffect>

/// Stateful entry of the "Add member" sheet, and of "Invite" for one who is there already — the twin of Compose `AddMemberRoute`.
struct AddMemberView: View {
    let route: any SplitRouteMemberForm
    @State private var model: AddMemberModel?

    var body: some View {
        AddMemberScreen(
            state: model?.state ?? .loading,
            isInviting: route is SplitRouteInviteMember,
            send: { model?.send($0) }
        )
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .presentationDetents([.medium, .large])
            .task {
                let model = model ?? AddMemberModel { ViewModels.shared.addMember(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension AddMemberUiState {
    static let loading = AddMemberUiState(isLoading: true, name: "", nameError: nil, nameMaxLength: 40, canSave: false,
        invitedName: nil, email: "", emailError: nil)
}

/// Stateless rendering — the twin of Compose `AddMemberScreen`.
struct AddMemberScreen: View {
    let state: AddMemberUiState
    /// The member is in the group already: only the email is asked for. Known before the content: a form that changes while
    /// it opens doesn't take the focus.
    let isInviting: Bool
    let send: (any AddMemberIntent) -> Void

    @State private var name = ""
    @State private var email = ""
    @FocusState private var focus: Field?

    private enum Field { case name, email }

    var body: some View {
        SheetScreen(
            title: title,
            confirm: isInviting ? Text("Invite") : Text("Add"),
            canConfirm: state.canSave,
            onCancel: { send(AddMemberIntentCloseClicked.shared) },
            onConfirm: { send(AddMemberIntentSaveClicked.shared) }
        ) {
            Form {
                if !isInviting { nameSection }
                emailSection
            }
            .disabled(state.isLoading)
        }
        // A disabled field can't take the focus, so it waits for the content.
        .onChange(of: state.isLoading, initial: true) { _, isLoading in
            if !isLoading { focus = isInviting ? .email : .name }
        }
    }

    private var title: Text {
        guard isInviting else { return Text("Add member") }
        return state.invitedName.map { Text("Invite \($0)") } ?? Text("Invite")
    }

    private var nameSection: some View {
        Section {
            TextField("Name", text: $name.onSet { send(AddMemberIntentNameChanged(name: $0)) })
                .textContentType(.givenName)
                .textInputAutocapitalization(.words)
                .submitLabel(.next)
                .focused($focus, equals: .name)
                .onSubmit { focus = .email }
        } footer: {
            if let error = state.nameError {
                FieldErrorText(error.message(maxLength: state.nameMaxLength))
            }
        }
        .plazaRowBackground()
    }

    private var emailSection: some View {
        Section {
            TextField(
                isInviting ? "Email in Plaza" : "Email in Plaza (optional)",
                text: $email.onSet { send(AddMemberIntentEmailChanged(email: $0)) }
            )
            .textContentType(.emailAddress)
            .keyboardType(.emailAddress)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .submitLabel(.done)
            .focused($focus, equals: .email)
            .onSubmit { send(AddMemberIntentSaveClicked.shared) }
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let error = state.emailError { FieldErrorText(error.message) }
                Text("With an email they get an invitation and see the group in their Plaza.")
            }
        }
        .plazaRowBackground()
    }
}

private extension InviteEmailError {
    var message: String {
        switch self {
        case .required: String(localized: "Enter an email")
        case .invalidFormat: String(localized: "This doesn’t look like an email address")
        case .noAccount: String(localized: "Nobody has a Plaza account with this email")
        case .inGroup: String(localized: "This person is already in the group or invited")
        }
    }
}

#Preview("Add") {
    let _ = PlazaFonts.register()
    AddMemberScreen(
        state: AddMemberUiState(isLoading: false, name: "Anna", nameError: .duplicate, nameMaxLength: 40, canSave: false,
        invitedName: nil, email: "", emailError: nil),
        isInviting: false,
        send: { _ in }
    )
}

#Preview("Invite") {
    let _ = PlazaFonts.register()
    AddMemberScreen(
        state: AddMemberUiState(isLoading: false, name: "", nameError: nil, nameMaxLength: 40, canSave: true,
        invitedName: "Bohdan", email: "", emailError: .noAccount),
        isInviting: true,
        send: { _ in }
    )
}
