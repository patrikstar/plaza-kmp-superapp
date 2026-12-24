import SwiftUI

/// A tinted square with one symbol at the start of a list row: a currency sign, the first letter of a group or a shop.
/// People get the round `InitialAvatar`. Decorative: VoiceOver reads the row's title. Twin of Compose `TintTile`.
public struct TintTile: View {
    private let symbol: String
    private let tint: PlazaTint

    public init(symbol: String, tint: PlazaTint) {
        self.symbol = symbol
        self.tint = tint
    }

    /// The first letter of `name` on the tint that belongs to that name.
    public init(name: String) {
        self.init(symbol: String(name.prefix(1)).uppercased(), tint: .of(name))
    }

    public var body: some View {
        Text(verbatim: symbol)
            .plazaTextStyle(.rowTitle)
            .foregroundStyle(tint.content)
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .frame(width: 44, height: 44)
            .background(tint.container, in: RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous))
            .accessibilityHidden(true)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    HStack {
        ForEach(PlazaTint.allCases, id: \.self) { TintTile(symbol: "₴", tint: $0) }
        TintTile(name: "Weekend in Lviv")
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
