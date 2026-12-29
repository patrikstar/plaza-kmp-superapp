import PlazaDesignSystem
import Shared
import SwiftUI

typealias AddMemberModel = KotlinScreenModel<AddMemberUiState, any AddMemberIntent, any AddMemberEffect>

/// Stateful entry of the "Add member" sheet — the twin of Compose `AddMemberRoute`.
struct AddMemberView: View {
    let route: any SplitRouteMemberForm
    @State private var model: AddMemberModel?

    var body: some View {
        AddMemberScreen(state: model?.state ?? .loading, send: { model?.send($0) })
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
    let send: (any AddMemberIntent) -> Void

    @State private var name = ""
    @FocusState private var isNameFocused: Bool

    var body: some View {
        SheetScreen(
            title: Text("Add member"),
            confirm: Text("Add"),
            canConfirm: state.canSave,
            onCancel: { send(AddMemberIntentCloseClicked.shared) },
            onConfirm: { send(AddMemberIntentSaveClicked.shared) }
        ) {
            Form {
                Section {
                    TextField("Name", text: $name.onSet { send(AddMemberIntentNameChanged(name: $0)) })
                        .textContentType(.givenName)
                        .textInputAutocapitalization(.words)
                        .submitLabel(.done)
                        .focused($isNameFocused)
                        .onSubmit { send(AddMemberIntentSaveClicked.shared) }
                } footer: {
                    if let error = state.nameError {
                        FieldErrorText(error.message(maxLength: state.nameMaxLength))
                    }
                }
                .plazaRowBackground()
            }
            .disabled(state.isLoading)
        }
        // A disabled field can't take the focus, so it waits for the content.
        .onChange(of: state.isLoading, initial: true) { _, isLoading in
            if !isLoading { isNameFocused = true }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    AddMemberScreen(
        state: AddMemberUiState(isLoading: false, name: "Anna", nameError: .duplicate, nameMaxLength: 40, canSave: false,
        invitedName: nil, email: "", emailError: nil),
        send: { _ in }
    )
}
