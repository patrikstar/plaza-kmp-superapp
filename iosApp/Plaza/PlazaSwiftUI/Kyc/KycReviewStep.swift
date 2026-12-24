import PlazaDesignSystem
import Shared
import SwiftUI

/// The last step: everything that will be sent, each part with a way to correct it.
struct KycReviewStep: View {
    let state: KycFormUiState
    let send: (any KycFormIntent) -> Void

    var body: some View {
        section(.personal) {
            textRow(.firstName)
            textRow(.lastName)
            dateRow(.birthDate)
            textRow(.taxNumber)
        }
        section(.document) {
            ValueRow(title: Text(KycField.documentType.title), value: state.documentType.title)
            textRow(.documentNumber)
            dateRow(.documentExpiresOn)
        }
        section(.photos) {
            ForEach(state.photos, id: \.kind) { photo in
                ValueRow(title: Text(verbatim: photo.kind.title), value: String(localized: "Added"))
            }
        }
        section(.address) {
            ValueRow(title: Text("Country"), value: CountryOption(code: state.countryCode).name)
            textRow(.city)
            textRow(.street)
            textRow(.postalCode)
        }
        section(.currency) {
            ValueRow(title: Text(KycField.currency.title), value: state.currencyCode)
        }
        Section {
            Toggle("My details are correct, and I agree that the bank checks them.", isOn: Binding(
                get: { state.hasConsent },
                set: { send(KycFormIntentConsentChanged(isGiven: $0)) }
            ))
            .foregroundStyle(Color.plazaTextPrimary)
        }
        .plazaRowBackground()
    }

    private func section(_ step: KycStep, @ViewBuilder rows: () -> some View) -> some View {
        Section {
            rows()
        } header: {
            HStack {
                Text(verbatim: step.title)
                Spacer()
                Button("Edit") { send(KycFormIntentEditClicked(step: step)) }
                    .textCase(nil)
                    .accessibilityLabel(Text("Edit: \(step.title)"))
            }
        }
        .plazaRowBackground()
    }

    private func textRow(_ field: KycField) -> some View {
        ValueRow(title: Text(field.title), value: state.text(field: field))
    }

    private func dateRow(_ field: KycField) -> some View {
        let date = state.dates[field].map { Date(epochDay: $0.epochDay).formatted(.birthDate) }
        return ValueRow(title: Text(field.title), value: date ?? "")
    }
}
