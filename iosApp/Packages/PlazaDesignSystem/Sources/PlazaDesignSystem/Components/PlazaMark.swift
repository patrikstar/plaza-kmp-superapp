import SwiftUI

/// Where the mark's dots are, in the units of the brand's 120-unit tile (`design/brand/README.md`).
public struct PlazaMarkPose: Equatable, Sendable {
    /// The dots' distance from the center.
    public let orbit: Double
    /// How far the dots have turned clockwise.
    public let rotation: Angle

    public init(orbit: Double, rotation: Angle) {
        self.orbit = orbit
        self.rotation = rotation
    }

    /// The mark as it is on the app icon.
    public static let atRest = PlazaMarkPose(orbit: 28, rotation: .zero)
}

/// The Plaza mark in its circle, as on the launch screen. Decorative: VoiceOver skips it, so the name belongs next to it.
/// Its colors are the brand's and not theme tokens: the launch screen looks the same in light and dark.
public struct PlazaMark: View {
    /// The size of the circle on the launch screen.
    public static let size: CGFloat = 160

    private let pose: PlazaMarkPose

    public init(pose: PlazaMarkPose = .atRest) {
        self.pose = pose
    }

    public var body: some View {
        // `Canvas` is SwiftUI's `Canvas {}` of Compose: immediate drawing, nothing to lay out.
        Canvas { context, size in
            let unit = min(size.width, size.height) / 120
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            context.fill(circle(at: center, radius: 60 * unit), with: .color(.circle))
            for index in 0 ..< 4 {
                let angle = pose.rotation.radians + Double(index) * .pi / 2
                let dot = CGPoint(
                    x: center.x + sin(angle) * pose.orbit * unit,
                    y: center.y - cos(angle) * pose.orbit * unit
                )
                context.fill(circle(at: dot, radius: 10 * unit), with: .color(.white))
            }
            context.fill(circle(at: center, radius: 12 * unit), with: .color(.centerDot))
        }
        .frame(width: Self.size, height: Self.size)
        .accessibilityHidden(true)
    }

    private func circle(at center: CGPoint, radius: Double) -> Path {
        Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: 2 * radius, height: 2 * radius))
    }
}

private extension Color {
    static let circle = Color(red: 0x4B / 255, green: 0x4B / 255, blue: 0xE0 / 255)
    static let centerDot = Color(red: 0x2E / 255, green: 0xE6 / 255, blue: 0xA6 / 255)
}

#Preview {
    PlazaMark()
}
