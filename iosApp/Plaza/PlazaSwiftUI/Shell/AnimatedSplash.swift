import PlazaDesignSystem
import SwiftUI

/// Continues the launch screen (ADR-013 Amendment 1), twin of Compose `AnimatedSplash`: the mark's dots spin, then the
/// name appears below. The first frame equals the launch screen, so the hand-over is invisible.
///
/// iOS shows the launch screen only until the app draws its first frame and gives no way to keep it longer (Android has
/// `setKeepOnScreenCondition`). So this view also covers the time until `isReady`: the mark simply rests.
struct AnimatedSplash: View {
    let isReady: Bool
    let onFinished: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var spin = 0.0
    @State private var isNameShown = false

    var body: some View {
        ZStack {
            Color.plazaBgCanvas
            SpinningMark(progress: spin)
            Text(verbatim: "Plaza")
                .plazaTextStyle(.display)
                .foregroundStyle(Color.plazaTextPrimary)
                .opacity(isNameShown ? 1 : 0)
                .offset(y: PlazaMark.size / 2 + PlazaSpacing.xxl + (isNameShown ? 0 : PlazaSpacing.md))
        }
        // The launch screen centers its image on the whole screen, not inside the safe area.
        .ignoresSafeArea()
        .task(id: isReady) {
            guard isReady else { return }
            do {
                try await play()
                onFinished()
            } catch {
                // Cancelled: the view is gone.
            }
        }
    }

    private func play() async throws {
        if reduceMotion {
            isNameShown = true
        } else {
            withAnimation(.linear(duration: Timing.spin)) { spin = 1 }
            try await Task.sleep(for: .seconds(Timing.spin))
            withAnimation(.plaza(PlazaMotion.easingStandard, duration: PlazaMotion.slow)) { isNameShown = true }
            try await Task.sleep(for: .seconds(PlazaMotion.slow))
        }
        try await Task.sleep(for: .seconds(Timing.hold))
    }

    private enum Timing {
        static let spin = 0.9
        static let hold = 0.3
    }
}

/// `Animatable`: SwiftUI calls `body` for every frame with a value between the old and the new `progress`, because the
/// pose doesn't follow from its two ends (they are the same).
private struct SpinningMark: View, Animatable {
    var progress: Double

    var animatableData: Double {
        get { progress }
        set { progress = newValue }
    }

    var body: some View {
        PlazaMark(pose: .spinning(at: progress))
    }
}

extension PlazaMarkPose {
    /// The dots spin towards the center and back out to their places. Same curves as in Compose `markPoseAt`.
    static func spinning(at progress: Double) -> PlazaMarkPose {
        let orbit = if progress < gatheredAt {
            lerp(atRest.orbit, gatheredOrbit, gather.value(at: progress / gatheredAt))
        } else {
            lerp(gatheredOrbit, atRest.orbit, spread.value(at: (progress - gatheredAt) / (1 - gatheredAt)))
        }
        return PlazaMarkPose(orbit: orbit, rotation: .degrees(360 * turn.value(at: progress)))
    }

    private static let gatheredAt = 0.45
    private static let gatheredOrbit = 9.0

    private static let gather = curve(0.5, 0, 0.5, 1)
    private static let turn = curve(0.45, 0, 0.3, 1)
    /// Goes past 1 and settles: the dots swing slightly beyond their places.
    private static let spread = curve(0.4, 0, 0.3, 1.5)

    private static func curve(_ x1: Double, _ y1: Double, _ x2: Double, _ y2: Double) -> UnitCurve {
        .bezier(startControlPoint: UnitPoint(x: x1, y: y1), endControlPoint: UnitPoint(x: x2, y: y2))
    }

    private static func lerp(_ from: Double, _ to: Double, _ fraction: Double) -> Double {
        from + (to - from) * fraction
    }
}

#Preview {
    let _ = PlazaFonts.register()
    AnimatedSplash(isReady: true, onFinished: {})
}
