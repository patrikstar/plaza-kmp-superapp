import SwiftUI

/// The first letter of a name in a circle — SwiftUI twin of Compose `InitialAvatar`.
/// Decorative: VoiceOver reads the name shown next to it.
public struct InitialAvatar: View {
    private let name: String
    private let size: CGFloat

    public init(name: String, size: CGFloat = 32) {
        self.name = name
        self.size = size
    }

    public var body: some View {
        Text(verbatim: String(name.prefix(1)).uppercased())
            .plazaTextStyle(.label)
            .foregroundStyle(Color.plazaTextPrimary)
            .frame(width: size, height: size)
            .background(Color.plazaSurfaceRaised, in: Circle())
            .accessibilityHidden(true)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    InitialAvatar(name: "Olena")
        .padding()
        .background(Color.plazaBgCanvas)
}
