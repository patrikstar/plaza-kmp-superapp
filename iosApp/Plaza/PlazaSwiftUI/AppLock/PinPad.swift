import PlazaDesignSystem
import Shared
import SwiftUI

/// A PIN and its own keyboard — the twin of Compose `PinPad`. The system's keyboard may be another app's.
struct PinPad: View {
    let title: Text
    let pin: PinEntry
    /// `nil` where they can't be used.
    var biometrics: Biometrics?
    let onDigit: (Int32) -> Void
    let onBackspace: () -> Void
    var onBiometrics: () -> Void = {}

    var body: some View {
        VStack(spacing: PlazaSpacing.md) {
            title
                .plazaTextStyle(.title)
                .foregroundStyle(Color.plazaTextPrimary)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            dots
            // Always there, so the keys don't move when an error comes.
            Text(verbatim: errorText ?? " ")
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaAmountNegative)
                .accessibilityHidden(errorText == nil)
            Grid(horizontalSpacing: PlazaSpacing.lg, verticalSpacing: PlazaSpacing.md) {
                ForEach([1, 4, 7], id: \.self) { first in
                    GridRow {
                        ForEach(first..<(first + 3), id: \.self) { digitKey($0) }
                    }
                }
                GridRow {
                    if let biometrics {
                        iconKey(biometrics.systemImage, Text("Use \(biometrics.name)"), action: onBiometrics)
                    } else {
                        Color.clear.frame(width: Self.keySize, height: Self.keySize)
                    }
                    digitKey(0)
                    iconKey("delete.backward", Text("Delete the last digit"), action: onBackspace)
                }
            }
        }
        .sensoryFeedback(.error, trigger: errorText) { _, error in error != nil }
        .onChange(of: errorText) { _, error in
            if let error { AccessibilityNotification.Announcement(error).post() }
        }
    }

    private static let keySize: CGFloat = 72

    private var dots: some View {
        let color = pin.error == nil ? Color.plazaBrandPrimary : Color.plazaAmountNegative
        return HStack(spacing: PlazaSpacing.md) {
            ForEach(0..<Int(pin.length), id: \.self) { index in
                Circle()
                    .strokeBorder(color, lineWidth: 2)
                    .background(index < Int(pin.enteredDigits) ? color : .clear, in: Circle())
                    .frame(width: 16, height: 16)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("\(Int(pin.enteredDigits)) of \(Int(pin.length)) digits entered"))
    }

    private var errorText: String? {
        guard let error = pin.error else { return nil }
        return switch onEnum(of: error) {
        case .wrong(let wrong): String(localized: "Wrong PIN. Attempts left: \(Int(wrong.attemptsLeft))")
        case .mismatch: String(localized: "The PINs don’t match. Start again.")
        }
    }

    private func digitKey(_ digit: Int) -> some View {
        Button { onDigit(Int32(digit)) } label: {
            Text(verbatim: "\(digit)")
                .plazaTextStyle(.headline)
                .foregroundStyle(Color.plazaTextPrimary)
                .frame(width: Self.keySize, height: Self.keySize)
                .background(Color.plazaSurfaceMuted, in: Circle())
        }
        // The keys are too big to grow with the text.
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private func iconKey(_ systemImage: String, _ label: Text, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.title2)
                .foregroundStyle(Color.plazaTextPrimary)
                .frame(width: Self.keySize, height: Self.keySize)
                .contentShape(Circle())
        }
        .accessibilityLabel(label)
    }
}
