import Shared
import SwiftUI
import UIKit

extension View {
    /// Tells the shared app lock about touches, typing and the app going away (ADR-042). Its return belongs to `AppLockWindow`. Once, at the root.
    func reportsUserActivity() -> some View {
        modifier(UserActivityReporter())
    }
}

private struct UserActivityReporter: ViewModifier {
    func body(content: Content) -> some View {
        content
            .background(WindowTouchObserver { UserActivity.shared.onUserAction() })
            // The keyboard is a window of its own, so its touches don't reach ours.
            .onReceive(NotificationCenter.default.publisher(for: UITextField.textDidChangeNotification)) { _ in
                UserActivity.shared.onUserAction()
            }
            .onReceive(NotificationCenter.default.publisher(for: UITextView.textDidChangeNotification)) { _ in
                UserActivity.shared.onUserAction()
            }
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
                UserActivity.shared.onBackground()
            }
    }
}

/// SwiftUI can't watch touches without taking them, UIKit can: a gesture recognizer on the window sees every touch, also in
/// sheets, which live in the same window. (On Android a sheet has a window of its own.)
private struct WindowTouchObserver: UIViewRepresentable {
    let onTouch: () -> Void

    func makeUIView(context: Context) -> TouchObserverView {
        TouchObserverView(onTouch: onTouch)
    }

    func updateUIView(_ uiView: TouchObserverView, context: Context) {}
}

private final class TouchObserverView: UIView {
    private let recognizer: TouchRecognizer

    init(onTouch: @escaping () -> Void) {
        recognizer = TouchRecognizer(onTouch: onTouch)
        super.init(frame: .zero)
        isUserInteractionEnabled = false
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("Created in code only")
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        recognizer.view?.removeGestureRecognizer(recognizer)
        window?.addGestureRecognizer(recognizer)
    }
}

/// Never recognizes anything, so it can't take a touch from a button or a scroll view.
private final class TouchRecognizer: UIGestureRecognizer {
    private let onTouch: () -> Void

    init(onTouch: @escaping () -> Void) {
        self.onTouch = onTouch
        super.init(target: nil, action: nil)
        cancelsTouchesInView = false
        delaysTouchesEnded = false
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
        onTouch()
        state = .failed
    }
}
