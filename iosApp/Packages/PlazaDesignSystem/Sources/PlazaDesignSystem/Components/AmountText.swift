import SwiftUI

/// Whether money comes in (you are owed / income) or goes out (you owe / expense).
public enum AmountDirection: Sendable {
    case positive, negative, neutral
}

public enum AmountSize: Sendable {
    case hero, row
}

/// A money amount — SwiftUI twin of Compose `AmountText`.
///
/// The design system does not format money: `formattedAmount` arrives ready (locale, currency, sign,
/// real minus U+2212). Fintech rules (ADR-010): the sign is part of the text (color is never the only signal),
/// and VoiceOver reads `accessibilityLabel` ("You are owed 350 hryvnias") instead of symbols.
public struct AmountText: View {
    private let formattedAmount: String
    private let direction: AmountDirection
    private let accessibilityText: String
    private let size: AmountSize

    public init(
        _ formattedAmount: String,
        direction: AmountDirection,
        accessibilityLabel: String,
        size: AmountSize = .row
    ) {
        self.formattedAmount = formattedAmount
        self.direction = direction
        self.accessibilityText = accessibilityLabel
        self.size = size
    }

    public var body: some View {
        Text(formattedAmount)
            .plazaTextStyle(size == .hero ? .amountHero : .amountRow)
            .foregroundStyle(color)
            // Amounts must never be truncated ("₴ 12 4…"): at huge Dynamic Type sizes shrink instead.
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            // Replaces what VoiceOver would read; the visual text stays unchanged.
            .accessibilityLabel(accessibilityText)
    }

    private var color: Color {
        switch direction {
        case .positive: .plazaAmountPositive
        case .negative: .plazaAmountNegative
        case .neutral: .plazaTextPrimary
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
        AmountText("₴ 12 480,50", direction: .neutral, accessibilityLabel: "Balance 12480 hryvnias 50 kopiyok", size: .hero)
        AmountText("+₴ 350,00", direction: .positive, accessibilityLabel: "You are owed 350 hryvnias")
        AmountText("−₴ 120,00", direction: .negative, accessibilityLabel: "You owe 120 hryvnias")
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
