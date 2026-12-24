import PlazaDesignSystem
import Shared
import SwiftUI

typealias EditProfileModel = KotlinScreenModel<EditProfileUiState, any EditProfileIntent, any EditProfileEffect>

/// A sheet that changes one part of the profile (ADR-045) — the twin of Compose `EditProfileRoute`.
struct EditProfileView: View {
    let route: AuthRouteEditProfile

    @State private var model: EditProfileModel?

    var body: some View {
        EditProfileScreen(part: route.part, state: model?.state, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? EditProfileModel { ViewModels.shared.editProfile(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

struct EditProfileScreen: View {
    let part: ProfilePart
    /// `nil` until the model exists.
    let state: EditProfileUiState?
    let send: (any EditProfileIntent) -> Void

    var body: some View {
        SheetScreen(
            title: part.title,
            confirm: Text("Save"),
            canConfirm: state?.canSave ?? false,
            onCancel: { send(EditProfileIntentCloseClicked.shared) },
            onConfirm: { send(EditProfileIntentSaveClicked.shared) }
        ) {
            if let state, !state.isLoading {
                if state.isLocked {
                    ContentUnavailableView {
                        Label("This can’t be changed any more: the bank has your identity check.", systemImage: "lock")
                    }
                } else if part == .country {
                    CountryList(selectedCode: state.countryCode) {
                        send(EditProfileIntentCountrySelected(countryCode: $0))
                    }
                } else {
                    EditProfileFields(state: state, send: send)
                }
            } else {
                ProgressView("Loading your data")
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
    }
}

/// Created when the profile is there, so the fields start with it. They keep local text: see `ExpenseFormFields`.
private struct EditProfileFields: View {
    let state: EditProfileUiState
    let send: (any EditProfileIntent) -> Void

    @State private var firstName: String
    @State private var lastName: String
    @State private var phone: String
    @FocusState private var focusedField: Field?

    private enum Field { case firstName, lastName, phone }

    init(state: EditProfileUiState, send: @escaping (any EditProfileIntent) -> Void) {
        self.state = state
        self.send = send
        _firstName = State(initialValue: state.firstName ?? "")
        _lastName = State(initialValue: state.lastName ?? "")
        _phone = State(initialValue: Kernel.shared.formatPhone(input: state.phone))
    }

    var body: some View {
        Form {
            switch state.part {
            case .name: nameSections
            case .birthDate: birthDateSection
            case .phone: phoneSection
            // A list with its own scrolling.
            case .country: EmptyView()
            }
        }
        .onAppear {
            switch state.part {
            case .name: focusedField = state.firstName == nil ? .lastName : .firstName
            case .phone: focusedField = .phone
            case .birthDate, .country: break
            }
        }
    }

    /// A name that can't be changed any more is `nil` and has no field.
    @ViewBuilder
    private var nameSections: some View {
        if state.firstName != nil {
            Section {
                TextField("First name", text: $firstName.onSet { send(EditProfileIntentFirstNameChanged(name: $0)) })
                    .textContentType(.givenName)
                    .textInputAutocapitalization(.words)
                    .focused($focusedField, equals: .firstName)
            } footer: {
                if let error = state.firstNameError {
                    FieldErrorText(
                        error.message(required: String(localized: "Enter your first name"), maxLength: state.maxNameLength)
                    )
                }
            }
            .plazaRowBackground()
        }
        if state.lastName != nil {
            Section {
                TextField("Last name", text: $lastName.onSet { send(EditProfileIntentLastNameChanged(name: $0)) })
                    .textContentType(.familyName)
                    .textInputAutocapitalization(.words)
                    .focused($focusedField, equals: .lastName)
            } footer: {
                if let error = state.lastNameError {
                    FieldErrorText(
                        error.message(required: String(localized: "Enter your last name"), maxLength: state.maxNameLength)
                    )
                }
            }
            .plazaRowBackground()
        }
    }

    private var birthDateSection: some View {
        Section {
            BirthDateField(title: "Date of birth", epochDay: state.birthDate?.epochDay) {
                send(EditProfileIntentBirthDateSelected(epochDay: $0))
            }
        } footer: {
            if let error = state.birthDateError { FieldErrorText(error.message(minAge: state.minAge)) }
        }
        .plazaRowBackground()
    }

    private var phoneSection: some View {
        Section {
            PhoneField(
                title: "Phone number",
                text: $phone.onSet { send(EditProfileIntentPhoneChanged(phone: $0.dialed)) }
            )
                .focused($focusedField, equals: .phone)
        } footer: {
            if let error = state.phoneError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
    }
}
