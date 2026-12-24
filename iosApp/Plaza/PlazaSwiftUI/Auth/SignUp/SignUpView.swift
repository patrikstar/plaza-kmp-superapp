import PlazaDesignSystem
import Shared
import SwiftUI

typealias SignUpModel = KotlinScreenModel<SignUpUiState, any SignUpIntent, any SignUpEffect>

/// Registration (ADR-040, ADR-044) — the twin of Compose `SignUpRoute`. The code from the email comes next.
struct SignUpView: View {
    @State private var model: SignUpModel?

    var body: some View {
        SignUpScreen(state: model?.state ?? .initial, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? SignUpModel { ViewModels.shared.signUp(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SignUpUiState {
    static let initial = SignUpUiState(
        firstName: "", lastName: "", birthDate: nil, countryCode: nil, phone: "", email: "", firstNameError: nil,
        lastNameError: nil, birthDateError: nil, countryError: nil, phoneError: nil, emailError: nil, passwordError: nil,
        canSubmit: true, canSavePassword: false
    )
}

/// Text fields keep local text: see `ExpenseFormFields`.
struct SignUpScreen: View {
    let state: SignUpUiState
    let send: (any SignUpIntent) -> Void

    @State private var firstName = ""
    @State private var lastName = ""
    @State private var phone = ""
    @State private var email = ""
    @State private var password = ""
    @FocusState private var focusedField: Field?

    private enum Field { case firstName, lastName, phone, email, password }

    var body: some View {
        AuthForm(
            title: Text(verbatim: String(localized: "auth.signUp.title", defaultValue: "Create an account")),
            subtitle: Text("We’ll email you a code to confirm the address.")
        ) {
            nameSections
            Section {
                BirthDateField(title: "Date of birth", epochDay: state.birthDate?.epochDay) {
                    focusedField = nil
                    send(SignUpIntentBirthDateSelected(epochDay: $0))
                }
            } footer: {
                if let error = state.birthDateError { FieldErrorText(error.message(minAge: state.minAge)) }
            }
            .plazaRowBackground()
            Section {
                CountryField(title: "Country of residence", countryCode: state.countryCode) {
                    send(SignUpIntentCountrySelected(countryCode: $0))
                }
            } footer: {
                if state.countryError != nil {
                    FieldErrorText(String(localized: "Choose the country you live in"))
                }
            }
            .plazaRowBackground()
            Section {
                PhoneField(
                    title: "Phone number",
                    text: $phone.onSet { send(SignUpIntentPhoneChanged(phone: $0.dialed)) }
                )
                    .focused($focusedField, equals: .phone)
            } footer: {
                if let error = state.phoneError { FieldErrorText(error.message) }
            }
            .plazaRowBackground()
            credentialSections
            Section {
                VStack(spacing: PlazaSpacing.sm) {
                    Button("Continue", action: submit)
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                        .disabled(!state.canSubmit)
                    Button("I already have an account") { send(SignUpIntentLogInClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                }
                .plazaButtonRow()
            }
        }
        // Choosing a country may put its code into the phone number: the only text Kotlin changes itself.
        .onChange(of: state.countryCode) { _, _ in phone = Kernel.shared.formatPhone(input: state.phone) }
    }

    @ViewBuilder
    private var nameSections: some View {
        Section {
            TextField("First name", text: $firstName.onSet { send(SignUpIntentFirstNameChanged(name: $0)) })
                .textContentType(.givenName)
                .textInputAutocapitalization(.words)
                .focused($focusedField, equals: .firstName)
                .submitLabel(.next)
                .onSubmit { focusedField = .lastName }
        } footer: {
            if let error = state.firstNameError {
                FieldErrorText(
                    error.message(required: String(localized: "Enter your first name"), maxLength: state.maxNameLength)
                )
            }
        }
        .plazaRowBackground()
        Section {
            TextField("Last name", text: $lastName.onSet { send(SignUpIntentLastNameChanged(name: $0)) })
                .textContentType(.familyName)
                .textInputAutocapitalization(.words)
                .focused($focusedField, equals: .lastName)
                .submitLabel(.done)
        } footer: {
            if let error = state.lastNameError {
                FieldErrorText(
                    error.message(required: String(localized: "Enter your last name"), maxLength: state.maxNameLength)
                )
            }
        }
        .plazaRowBackground()
    }

    @ViewBuilder
    private var credentialSections: some View {
        Section {
            EmailField(email: $email.onSet { send(SignUpIntentEmailChanged(email: $0)) })
                .focused($focusedField, equals: .email)
                .submitLabel(.next)
                .onSubmit { focusedField = .password }
        } footer: {
            if let error = state.emailError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
        Section {
            PasswordField(
                title: "Password",
                text: $password.onSet { send(SignUpIntentPasswordChanged(password: $0)) },
                contentType: .newPassword
            )
                .focused($focusedField, equals: .password)
                .submitLabel(.go)
                .onSubmit(submit)
        } footer: {
            if let error = state.passwordError {
                FieldErrorText(
                    error.message(minLength: state.minPasswordLength, maxLength: state.maxPasswordLength)
                )
            }
        }
        .plazaRowBackground()
    }

    private func submit() {
        focusedField = nil
        send(SignUpIntentSubmitClicked.shared)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        SignUpScreen(
            state: SignUpUiState(
                firstName: "", lastName: "", birthDate: nil, countryCode: "UA", phone: "+380", email: "",
                firstNameError: .required, lastNameError: nil, birthDateError: .tooYoung, countryError: nil,
                phoneError: .invalidFormat, emailError: nil, passwordError: .tooShort, canSubmit: true,
                canSavePassword: false
            ),
            send: { _ in }
        )
    }
}
