import PlazaDesignSystem
import Shared
import SwiftUI

/// Where the parcel goes, and how far it is.
struct ParcelCard: View {
    let parcel: ParcelUi

    var body: some View {
        PlazaCard {
            Text("Parcel \(parcel.number)")
                .plazaTextStyle(.rowTitle)
                .foregroundStyle(Color.plazaTextPrimary)
                .textSelection(.enabled)
                .accessibilityAddTraits(.isHeader)
            Text("To locker \(parcel.lockerId): \(parcel.city), \(parcel.address)")
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                .padding(.bottom, PlazaSpacing.xs)
            ForEach(parcel.steps, id: \.kind) { ParcelStepRow(step: $0) }
        }
    }
}

private struct ParcelStepRow: View {
    let step: ParcelStepUi

    var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            Circle()
                .fill(step.at == nil ? Color.plazaBorderSubtle : Color.plazaBrandPrimary)
                .frame(width: 8, height: 8)
            Text(verbatim: step.kind.text)
                .plazaTextStyle(.body)
                .foregroundStyle(step.at == nil ? Color.plazaTextSecondary : Color.plazaTextPrimary)
            Spacer(minLength: 0)
            if let at = step.at {
                Text(verbatim: "\(at.day.text), \(at.time)")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
        }
        .padding(.vertical, PlazaSpacing.xxs)
        .accessibilityElement(children: .combine)
        // Only the color tells it apart otherwise.
        .accessibilityValue(step.at == nil ? Text("Still to come") : Text(verbatim: ""))
    }
}

private extension ParcelStepKindUi {
    var text: String {
        switch self {
        case .accepted: String(localized: "Accepted")
        case .inTransit: String(localized: "On its way")
        case .ready: String(localized: "In the locker")
        case .collected: String(localized: "Collected")
        }
    }
}
