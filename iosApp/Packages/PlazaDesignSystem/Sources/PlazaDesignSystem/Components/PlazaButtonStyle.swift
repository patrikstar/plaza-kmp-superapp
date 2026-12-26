import SwiftUI

/// Plaza button look — SwiftUI twin of Compose `PlazaButton`.
///
/// SwiftUI separates WHAT a button is (`Button(action:label:)`, built-in accessibility, keyboard, hit testing)
/// from HOW it looks (`ButtonStyle`). Compose instead wraps a Material `Button` in our own composable.
/// Usage: `Button("Add expense") { … }.buttonStyle(PlazaButtonStyle(.primary))`.
public struct PlazaButtonStyle: ButtonStyle {
    public enum Kind: Sendable {
        case primary, secondary
    }

    private let kind: Kind
    private let fullWidth: Bool

    @Environment(\.isEnabled) private var isEnabled

    public init(_ kind: Kind = .primary, fullWidth: Bool = false) {
        self.kind = kind
        self.fullWidth = fullWidth
    }

    public func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous)
        configuration.label
            .plazaTextStyle(.label)
            .multilineTextAlignment(.center)
            .padding(.horizontal, PlazaSpacing.lg)
            .padding(.vertical, PlazaSpacing.sm)
            // HIG minimum touch target is 44pt (Material uses 48dp).
            .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: 44)
            .foregroundStyle(kind == .primary ? Color.plazaOnBrand : Color.plazaTextPrimary)
            .background(kind == .primary ? Color.plazaBrandPrimary : Color.clear, in: shape)
            .overlay {
                if kind == .secondary {
                    shape.strokeBorder(Color.plazaBorderSubtle, lineWidth: 1)
                }
            }
            .contentShape(shape)
            .opacity(isEnabled ? 1 : 0.4)
            // iOS convention: pressed buttons dim/shrink slightly (Material uses a ripple instead).
            .scaleEffect(configuration.isPressed ? 0.98 : 1)
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(.plaza(PlazaMotion.easingStandard, duration: PlazaMotion.fast), value: configuration.isPressed)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    VStack(spacing: PlazaSpacing.sm) {
        Button("Add expense") {}.buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
        Button("Settle up") {}.buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
        Button("Disabled") {}.buttonStyle(PlazaButtonStyle(.primary)).disabled(true)
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
