import SwiftUI

/// A short status on a soft fill. The text says it all: the color is never the only signal (ADR-010).
public struct TintChip: View {
    private let text: Text
    private let tint: PlazaTint

    public init(_ text: Text, tint: PlazaTint) {
        self.text = text
        self.tint = tint
    }

    public var body: some View {
        text
            .plazaTextStyle(.caption)
            .foregroundStyle(tint.content)
            .padding(.horizontal, PlazaSpacing.sm)
            .padding(.vertical, PlazaSpacing.xxs)
            .background(tint.container, in: Capsule())
    }
}

#Preview {
    let _ = PlazaFonts.register()
    TintChip(Text(verbatim: "Demo"), tint: .indigo)
}
