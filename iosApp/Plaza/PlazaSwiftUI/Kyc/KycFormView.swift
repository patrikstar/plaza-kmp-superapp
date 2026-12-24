import PlazaDesignSystem
import Shared
import SwiftUI

typealias KycFormModel = KotlinScreenModel<KycFormUiState, any KycFormIntent, any KycFormEffect>

/// The application, one step at a time (ADR-037) — the twin of Compose `KycFormRoute`. The steps and the camera are one
/// screen in Kotlin, not routes.
struct KycFormView: View {
    @State private var model: KycFormModel?

    var body: some View {
        KycFormScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? KycFormModel { ViewModels.shared.kycForm(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension KycFormUiState {
    static let loading = KycFormUiState(
        isLoading: true, step: .personal, texts: [:], dates: [:], documentType: .idCard, photos: [], camera: nil,
        countryCode: "", currencies: [], currencyCode: "", errors: [:], hasConsent: false
    )
}

struct KycFormScreen: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text(verbatim: state.camera?.title ?? state.step.title), isCompact: true)
            // The system's button and swipe leave the screen: right for the first step, but a later one goes one step back.
            .navigationBarBackButtonHidden(goesStepBack)
            .toolbar {
                if goesStepBack {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Back", systemImage: "chevron.backward") { send(KycFormIntentBackClicked.shared) }
                            // As the system's own back button.
                            .tint(.primary)
                    }
                }
            }
            .animation(.easeInOut(duration: PlazaMotion.fast), value: state.step)
    }

    private var goesStepBack: Bool { state.step != .personal || state.camera != nil }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your application")
        } else if let kind = state.camera {
            // Not a cover over the form: the progress and the errors of sending are shown by this same screen.
            PhotoCameraView(kind: kind) { send(KycFormIntentPhotoConfirmed(jpeg: Kernel.shared.bytes(data: $0))) }
        } else {
            form
        }
    }

    private var form: some View {
        Form {
            Section {
                VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                    Text("Step \(Int(state.stepNumber)) of \(Int(state.stepCount))")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                    ProgressView(value: Double(state.stepNumber), total: Double(state.stepCount))
                        // The text above says the same.
                        .accessibilityHidden(true)
                }
                // In line with the text of the rows, and out of the section's round corners, which would cut it.
                .padding(.horizontal, PlazaSpacing.md)
                .plazaButtonRow()
            }
            step
            Section {
                Button(state.step == .review ? "Send for review" : "Continue") {
                    send(KycFormIntentContinueClicked.shared)
                }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .disabled(!state.canContinue)
                .plazaButtonRow()
            }
        }
        .plazaListStyle()
        .listSectionSpacing(.compact)
        .scrollDismissesKeyboard(.interactively)
        // A new step starts at its top, with its own fields.
        .id(state.step)
    }

    @ViewBuilder
    private var step: some View {
        switch state.step {
        case .personal: PersonalStep(state: state, send: send)
        case .document: DocumentStep(state: state, send: send)
        case .photos: PhotosStep(photos: state.photos, send: send)
        case .address: AddressStep(state: state, send: send)
        case .currency: CurrencyStep(state: state, send: send)
        case .review: KycReviewStep(state: state, send: send)
        }
    }
}

private struct PersonalStep: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        Section {
            KycText.sandboxNote
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
                .padding(.horizontal, PlazaSpacing.md)
                .plazaButtonRow()
        }
        Section {
            KycTextField(field: .firstName, state: state, send: send)
                .textContentType(.givenName)
                .textInputAutocapitalization(.words)
            KycTextField(field: .lastName, state: state, send: send)
                .textContentType(.familyName)
                .textInputAutocapitalization(.words)
        } footer: {
            Text("In Latin letters, as in your document.")
        }
        .plazaRowBackground()
        Section {
            KycDateField(field: .birthDate, range: .past, state: state, send: send)
            KycTextField(field: .taxNumber, state: state, send: send)
                .keyboardType(.numberPad)
        }
        .plazaRowBackground()
    }
}

private struct DocumentStep: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        Section {
            Picker(KycField.documentType.title, selection: Binding(
                get: { state.documentType },
                set: { send(KycFormIntentDocumentTypeSelected(type: $0)) }
            )) {
                ForEach([KycDocumentType.idCard, .passport], id: \.self) { type in
                    Text(verbatim: type.title).tag(type)
                }
            }
            .pickerStyle(.segmented)
            .plazaButtonRow()
        } header: {
            Text(KycField.documentType.title)
        }
        Section {
            KycTextField(field: .documentNumber, state: state, send: send)
                .keyboardType(state.documentType == .idCard ? .numberPad : .asciiCapable)
                .textInputAutocapitalization(.characters)
            KycDateField(field: .documentExpiresOn, range: .future, state: state, send: send)
        }
        .plazaRowBackground()
    }
}

private struct PhotosStep: View {
    let photos: [KycPhotoUi]
    let send: (any KycFormIntent) -> Void

    var body: some View {
        Section {
            ForEach(photos, id: \.kind) { photo in
                Button { send(KycFormIntentPhotoClicked(kind: photo.kind)) } label: { row(for: photo) }
            }
        } footer: {
            Text("The bank deletes the photos as soon as it has answered. You don’t need a real document: any card will do.")
        }
        .plazaRowBackground()
    }

    private func row(for photo: KycPhotoUi) -> some View {
        HStack(spacing: PlazaSpacing.sm) {
            Image(systemName: photo.isTaken ? "checkmark.circle.fill" : "camera")
                .font(.title3)
                .foregroundStyle(photo.isTaken ? Color.plazaAmountPositive : Color.plazaBrandPrimary)
                .frame(width: 32)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: photo.kind.title)
                    .plazaTextStyle(.rowTitle)
                    .foregroundStyle(Color.plazaTextPrimary)
                if photo.isTaken {
                    Text("Added").foregroundStyle(Color.plazaTextSecondary)
                } else if photo.isMissing {
                    Text("This photo is missing").foregroundStyle(Color.plazaAmountNegative)
                }
            }
            .plazaTextStyle(.caption)
            Spacer()
            Text(photo.isTaken ? "Take it again" : "Take a photo")
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaBrandPrimary)
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

private struct AddressStep: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        Section {
            ValueRow(title: Text("Country"), value: CountryOption(code: state.countryCode).name, isLocked: true)
        } footer: {
            Text("The country comes from your profile.")
        }
        .plazaRowBackground()
        Section {
            KycTextField(field: .city, state: state, send: send)
                .textContentType(.addressCity)
                .textInputAutocapitalization(.words)
            KycTextField(field: .street, state: state, send: send)
                .textContentType(.streetAddressLine1)
                .textInputAutocapitalization(.words)
            KycTextField(field: .postalCode, state: state, send: send)
                .textContentType(.postalCode)
        }
        .plazaRowBackground()
    }
}

private struct CurrencyStep: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        Section {
            Picker(KycField.currency.title, selection: Binding(
                get: { state.currencyCode },
                set: { send(KycFormIntentCurrencySelected(currencyCode: $0)) }
            )) {
                ForEach(state.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
            }
            .pickerStyle(.inline)
            .labelsHidden()
        } header: {
            Text(KycField.currency.title)
        } footer: {
            Text("Your first account will be in this currency. You can open accounts in the others later.")
        }
        .plazaRowBackground()
    }
}

/// Local text, as in the other forms, with its error under it in the same row: a step has several fields in a section.
private struct KycTextField: View {
    let field: KycField
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    @State private var text: String

    init(field: KycField, state: KycFormUiState, send: @escaping (any KycFormIntent) -> Void) {
        self.field = field
        self.state = state
        self.send = send
        _text = State(initialValue: state.text(field: field))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            TextField(field.title, text: $text.onSet { send(KycFormIntentTextChanged(field: field, text: $0)) })
                .autocorrectionDisabled()
            KycErrorText(error: state.errors[field])
        }
    }
}

private struct KycDateField: View {
    let field: KycField
    let range: DateFieldRange
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        DateField(title: field.title, epochDay: state.dates[field]?.epochDay, range: range) {
            send(KycFormIntentDateSelected(field: field, epochDay: $0))
        }
        KycErrorText(error: state.errors[field])
    }
}

private struct KycErrorText: View {
    let error: KycFieldError?

    var body: some View {
        if let error {
            FieldErrorText(error.message).plazaTextStyle(.caption)
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        KycFormScreen(
            state: KycFormUiState(
                isLoading: false, step: .photos, texts: [:], dates: [:], documentType: .idCard,
                photos: [
                    KycPhotoUi(kind: .documentFront, isTaken: true, isMissing: false),
                    KycPhotoUi(kind: .documentBack, isTaken: false, isMissing: true),
                    KycPhotoUi(kind: .selfie, isTaken: false, isMissing: false),
                ],
                camera: nil, countryCode: "UA", currencies: ["EUR", "UAH"], currencyCode: "EUR", errors: [:], hasConsent: false
            ),
            send: { _ in }
        )
    }
}
