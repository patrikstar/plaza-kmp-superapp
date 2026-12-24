import SwiftUI

/// The first letter of a name in a circle — SwiftUI twin of Compose `InitialAvatar`.
/// Decorative: VoiceOver reads the name shown next to it. The fill is `surface.muted`, which stands out on the
/// canvas, cards and sheets in both themes.
public struct InitialAvatar: View {
    private let name: String
    private let size: CGFloat

    public init(name: String, size: CGFloat = 32) {
        self.name = name
        self.size = size
    }

    public var body: some View {
        Text(verbatim: String(name.prefix(1)).uppercased())
            .plazaTextStyle(size < 56 ? .label : .headline)
            .foregroundStyle(Color.plazaTextPrimary)
            .frame(width: size, height: size)
            .background(Color.plazaSurfaceMuted, in: Circle())
            .accessibilityHidden(true)
    }
}

#Preview("Light") {
    let _ = PlazaFonts.register()
    InitialAvatar(name: "Olena")
        .padding()
        .background(Color.plazaSurfaceDefault)
        .preferredColorScheme(.light)
}

#Preview("Dark") {
    let _ = PlazaFonts.register()
    InitialAvatar(name: "Olena")
        .padding()
        .background(Color.plazaSurfaceDefault)
        .preferredColorScheme(.dark)
}
