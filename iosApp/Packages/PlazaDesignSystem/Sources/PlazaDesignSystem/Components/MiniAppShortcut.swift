import SwiftUI

/// The icon of a mini-app with its name, like on the iPhone's own Home Screen — twin of Compose `MiniAppShortcut`.
public struct MiniAppShortcut: View {
    private let title: String
    private let systemImage: String
    private let tint: PlazaTint
    private let action: () -> Void

    public init(title: String, systemImage: String, tint: PlazaTint, action: @escaping () -> Void) {
        self.title = title
        self.systemImage = systemImage
        self.tint = tint
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            VStack(spacing: PlazaSpacing.xxs) {
                Image(systemName: systemImage)
                    .font(.title2)
                    .foregroundStyle(tint.content)
                    .frame(width: 56, height: 56)
                    .background(tint.container, in: RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous))
                    .accessibilityHidden(true)
                Text(verbatim: title)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            .padding(.vertical, PlazaSpacing.xs)
            .frame(width: 88)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    let _ = PlazaFonts.register()
    HStack(alignment: .top) {
        MiniAppShortcut(title: "Split", systemImage: "person.2", tint: .coral) {}
        MiniAppShortcut(title: "Exchange rates", systemImage: "arrow.left.arrow.right", tint: .mint) {}
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
