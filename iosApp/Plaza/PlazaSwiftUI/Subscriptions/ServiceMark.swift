import PlazaDesignSystem
import Shared
import SwiftUI
import UIKit

/// A subscription at the start of a row — twin of Compose `ServiceMark`: the service's icon on the brand's color, its first
/// letter where there is no icon, and `TintTile` for one added by hand. Decorative: VoiceOver reads the row's title.
///
/// The icons are in the asset catalog under the service's id; `feature/subscriptions/ui/ICONS.md` lists their sources.
struct ServiceMark: View {
    let name: String
    let mark: ServiceMarkUi?

    var body: some View {
        if let mark {
            let shape = RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous)
            symbol(of: mark)
                .foregroundStyle(mark.isLight ? Color.black : .white)
                .frame(width: 44, height: 44)
                .background(mark.background, in: shape)
                // A black brand would have no edge on a dark screen.
                .overlay(shape.strokeBorder(Color.plazaBorderSubtle, lineWidth: 1))
                .accessibilityHidden(true)
        } else {
            TintTile(name: name)
        }
    }

    @ViewBuilder
    private func symbol(of mark: ServiceMarkUi) -> some View {
        if let icon = UIImage(named: "Services/\(mark.serviceId)") {
            Image(uiImage: icon)
                .resizable()
                .scaledToFit()
                .frame(width: 24, height: 24)
        } else {
            Text(verbatim: String(name.prefix(1)).uppercased())
                .plazaTextStyle(.rowTitle)
        }
    }
}

private extension ServiceMarkUi {
    /// Red, green and blue, `0...1`.
    var channels: [Double] {
        [16, 8, 0].map { Double((color >> $0) & 0xFF) / 255 }
    }

    var background: Color {
        Color(red: channels[0], green: channels[1], blue: channels[2])
    }

    /// Yellow and light green need dark content; red and orange read better with white.
    var isLight: Bool {
        // The relative luminance of WCAG, as in Compose.
        let linear = channels.map { $0 <= 0.04045 ? $0 / 12.92 : pow(($0 + 0.055) / 1.055, 2.4) }
        return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2] > 0.4
    }
}

#Preview {
    let _ = PlazaFonts.register()
    HStack {
        ServiceMark(name: "Spotify", mark: ServiceMarkUi(serviceId: "spotify", color: 0x1ED760))
        ServiceMark(name: "Notion", mark: ServiceMarkUi(serviceId: "notion", color: 0x000000))
        ServiceMark(name: "Disney+", mark: ServiceMarkUi(serviceId: "disney-plus", color: 0x113CCF))
        ServiceMark(name: "Gym", mark: nil)
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
