import Charts
import PlazaDesignSystem
import Shared
import SwiftUI

/// The month's spending as a ring (ADR-026). Compose draws it on a Canvas; here Apple's own Swift Charts has it ready.
/// VoiceOver hears only `accessibilityText`: arcs mean nothing to it, the list below carries the same numbers.
struct DonutChart<Center: View>: View {
    let slices: [DonutSlice]
    let accessibilityText: String
    @ViewBuilder let center: Center

    var body: some View {
        Chart {
            if slices.isEmpty {
                SectorMark(angle: .value(Text(verbatim: ""), 1), innerRadius: .ratio(Self.hole))
                    .foregroundStyle(Color.plazaSurfaceMuted)
            }
            ForEach(Array(slices.enumerated()), id: \.offset) { _, slice in
                SectorMark(
                    angle: .value(Text(verbatim: ""), Double(slice.fraction)),
                    innerRadius: .ratio(Self.hole),
                    // A lone slice is a full ring: a gap would read as "something is missing".
                    angularInset: slices.count > 1 ? 1.5 : 0
                )
                .foregroundStyle(Color.category(slice.colorIndex))
            }
        }
        .chartLegend(.hidden)
        .frame(width: Self.size, height: Self.size)
        .overlay {
            center
                .frame(maxWidth: Self.size * Self.hole - PlazaSpacing.md)
                // The hole doesn't grow with the text.
                .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        }
        .animation(.plaza(PlazaMotion.easingStandard, duration: PlazaMotion.slow), value: slices)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: accessibilityText))
    }

    private static var size: CGFloat { 200 }
    /// The part of the radius that is empty.
    private static var hole: CGFloat { 0.78 }
}

#Preview {
    let _ = PlazaFonts.register()
    DonutChart(
        slices: [DonutSlice(colorIndex: 0, fraction: 0.6), DonutSlice(colorIndex: 1, fraction: 0.4)],
        accessibilityText: ""
    ) {
        AmountText("₴ 9 650,00", direction: .neutral, accessibilityLabel: "")
    }
}
