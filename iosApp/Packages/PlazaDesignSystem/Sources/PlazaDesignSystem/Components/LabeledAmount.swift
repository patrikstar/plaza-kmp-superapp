import SwiftUI

/// A caption above an amount: "You are owed" / "+₴ 230,00" — SwiftUI twin of Compose `LabeledAmount`.
///
/// The caption is hidden from VoiceOver; the amount reads "You are owed ₴ 230,00" instead of "+₴ 230,00"
/// (VoiceOver reads "+"/"−" literally, and the words already carry the direction).
public struct LabeledAmount: View {
    private let label: String
    private let formattedAmount: String
    private let direction: AmountDirection
    private let size: AmountSize
    private let alignment: HorizontalAlignment

    public init(
        label: String,
        formattedAmount: String,
        direction: AmountDirection,
        size: AmountSize = .row,
        alignment: HorizontalAlignment = .trailing
    ) {
        self.label = label
        self.formattedAmount = formattedAmount
        self.direction = direction
        self.size = size
        self.alignment = alignment
    }

    public var body: some View {
        VStack(alignment: alignment, spacing: PlazaSpacing.xxs) {
            Text(verbatim: label)
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                .accessibilityHidden(true)
            AmountText(
                formattedAmount,
                direction: direction,
                accessibilityLabel: amountAccessibilityLabel(label: label, formattedAmount: formattedAmount),
                size: size
            )
        }
    }
}

/// "You are owed" + "+₴ 230,00" -> "You are owed ₴ 230,00": what VoiceOver should say for a labeled amount.
public func amountAccessibilityLabel(label: String, formattedAmount: String) -> String {
    "\(label) \(formattedAmount.withoutSign)"
}

public extension String {
    /// "+₴ 230,00" / "−₴ 1 450,00" (U+2212) -> "₴ 230,00". Only a leading sign is removed.
    var withoutSign: String {
        guard let first, first == "+" || first == "\u{2212}" else { return self }
        return String(dropFirst())
    }
}

#Preview {
    let _ = PlazaFonts.register()
    VStack(alignment: .leading, spacing: PlazaSpacing.md) {
        LabeledAmount(label: "You are owed", formattedAmount: "+₴ 230,00", direction: .positive)
        LabeledAmount(label: "You owe", formattedAmount: "\u{2212}₴ 1 450,00", direction: .negative)
        LabeledAmount(label: "You are owed", formattedAmount: "+₴ 230,00", direction: .positive, size: .hero, alignment: .leading)
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
