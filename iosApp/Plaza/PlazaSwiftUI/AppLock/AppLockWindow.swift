import PlazaDesignSystem
import Shared
import SwiftUI
import UIKit

typealias LockModel = KotlinScreenModel<LockUiState, any LockIntent, any LockEffect>

/// The lock over the whole app and the question "Are you still here?" (ADR-042) — the twin of Compose `AppLockGate`.
///
/// It is a window of its own above the app's: a view of the app's window would lie under its sheets and alerts. So everything
/// under the lock stays as it is, with an open sheet and what was typed in it. Create it after `AppStart`.
@MainActor
final class AppLockWindow {
    private let model = LockModel { ViewModels.shared.lock(store: $0) }
    private var window: UIWindow?
    private weak var coveredWindow: UIWindow?

    init() {
        update()
    }

    func observe() async {
        async let mirror: Void = model.observe()
        async let returns: Void = observeReturns()
        for await _ in model.viewModel.state {
            update()
        }
        _ = await (mirror, returns)
    }

    /// Before the first frame of an app that comes back. Not `scenePhase`: it changes only after that frame.
    private func observeReturns() async {
        for await _ in NotificationCenter.default.notifications(named: UIApplication.willEnterForegroundNotification) {
            model.send(LockIntentAppShown.shared)
            update()
        }
    }

    private func update() {
        model.refreshState()
        if model.state.stage == .open { uncover() } else { cover() }
    }

    private func cover() {
        guard window == nil, let scene = UIApplication.shared.connectedScenes.firstWindowScene else { return }
        let covered = scene.keyWindow ?? scene.windows.first
        // The keyboard is above every window.
        covered?.endEditing(true)
        covered?.accessibilityElementsHidden = true
        let controller = UIHostingController(rootView: LockRootView(model: model))
        controller.view.backgroundColor = .clear
        let window = UIWindow(windowScene: scene)
        window.windowLevel = .alert + 1
        window.rootViewController = controller
        // The theme chosen in Settings belongs to the app's window only.
        if let style = covered?.rootViewController?.traitCollection.userInterfaceStyle {
            window.overrideUserInterfaceStyle = style
        }
        window.makeKeyAndVisible()
        self.window = window
        coveredWindow = covered
    }

    private func uncover() {
        guard let window else { return }
        window.isHidden = true
        self.window = nil
        coveredWindow?.accessibilityElementsHidden = false
        coveredWindow?.makeKey()
    }
}

private extension Set<UIScene> {
    var firstWindowScene: UIWindowScene? {
        lazy.compactMap { $0 as? UIWindowScene }.first
    }
}

private struct LockRootView: View {
    let model: LockModel

    var body: some View {
        let state = model.state
        ZStack {
            switch state.stage {
            case .open:
                Color.clear
            case .asking:
                StillHereView(secondsLeft: Int(state.secondsLeft), willLock: state.hasPin) { model.send($0) }
            case .locked:
                LockScreen(state: state) { model.send($0) }
            case .closing:
                // The session is ending: neither the screens nor the PIN pad.
                Color.plazaBgCanvas.ignoresSafeArea()
            }
        }
        .tint(.plazaBrandPrimary)
        .plazaOverlays(
            model.overlays,
            onDismiss: { model.dismiss($0) },
            onAction: { model.onDialogAction($0, $1) }
        )
        .alert(
            Text("Log in again?"),
            isPresented: model.overlays.presents(LockDialogConfirmForgotPin.self, onDismiss: { model.dismiss($0) })
        ) {
            Button("Log in again") { model.send(LockIntentForgotPinConfirmed.shared) }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("You’ll need your password and a code from the email. Your data stays on this phone, and you can create a new PIN.")
        }
    }
}

/// Not a system alert: the seconds in it change. Only its buttons close it: a touch outside may be a pocket.
private struct StillHereView: View {
    let secondsLeft: Int
    let willLock: Bool
    let send: (any LockIntent) -> Void

    var body: some View {
        ZStack {
            Color.black.opacity(0.4).ignoresSafeArea()
            VStack(spacing: PlazaSpacing.md) {
                Text("Are you still here?")
                    .plazaTextStyle(.title)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .accessibilityAddTraits(.isHeader)
                message
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .monospacedDigit()
                VStack(spacing: PlazaSpacing.xs) {
                    Button("Yes, I’m here") { send(LockIntentStayClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    Button("Log out") { send(LockIntentLogOutClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                }
            }
            .multilineTextAlignment(.center)
            .padding(PlazaSpacing.lg)
            .frame(maxWidth: 340)
            .background(Color.plazaSurfaceDefault, in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
            .padding(PlazaSpacing.md)
        }
        .accessibilityAddTraits(.isModal)
    }

    private var message: Text {
        willLock
            ? Text("Plaza will lock in \(secondsLeft) s to keep your money safe.")
            : Text("You’ll be logged out in \(secondsLeft) s to keep your money safe.")
    }
}
