import SwiftUI

/// The icon of a mini-app with its name, like on the iPhone's own Home Screen — twin of Compose `MiniAppShortcut`.
public struct MiniAppShortcut: View {
    private let title: String
    private let systemImage: String
    private let tint: PlazaTint
    private let badge: Int
    private let action: () -> Void

    /// - Parameter badge: a number on the icon's corner; `0` for none. VoiceOver needs words for it: give them to the button as
    ///   its `accessibilityValue`.
    public init(
        title: String, systemImage: String, tint: PlazaTint, badge: Int = 0, action: @escaping () -> Void
    ) {
        self.title = title
        self.systemImage = systemImage
        self.tint = tint
        self.badge = badge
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
                    .overlay(alignment: .topTrailing) {
                        if badge > 0 { count.offset(x: PlazaSpacing.xs, y: -PlazaSpacing.xs) }
                    }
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

    private var count: some View {
        Text(verbatim: badge > 99 ? "99+" : "\(badge)")
            .plazaTextStyle(.caption)
            .foregroundStyle(Color.plazaOnBrand)
            .padding(.horizontal, PlazaSpacing.xs)
            .frame(minWidth: 24, minHeight: 24)
            .background(Color.plazaBrandPrimary, in: Capsule())
            .fixedSize()
    }
}

#Preview {
    let _ = PlazaFonts.register()
    HStack(alignment: .top) {
        MiniAppShortcut(title: "Split", systemImage: "person.2", tint: .coral) {}
        MiniAppShortcut(title: "Exchange rates", systemImage: "arrow.left.arrow.right", tint: .mint, badge: 3) {}
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
