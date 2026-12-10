import SwiftUI

/// A content container on `surface.default` with a subtle border — SwiftUI twin of Compose `PlazaCard`.
///
/// `@ViewBuilder` is SwiftUI's analogue of a `@Composable ColumnScope.() -> Unit` content lambda.
public struct PlazaCard<Content: View>: View {
    private let content: Content

    public init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    public var body: some View {
        let shape = RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous)
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(PlazaSpacing.md)
        .background(Color.plazaSurfaceDefault, in: shape)
        .overlay(shape.strokeBorder(Color.plazaBorderSubtle, lineWidth: 1))
    }
}

#Preview {
    let _ = PlazaFonts.register()
    PlazaCard {
        Text("Total balance")
            .plazaTextStyle(.caption)
            .foregroundStyle(Color.plazaTextSecondary)
        AmountText("₴ 12 480,50", direction: .neutral, accessibilityLabel: "Balance 12480 hryvnias 50 kopiyok", size: .hero)
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
