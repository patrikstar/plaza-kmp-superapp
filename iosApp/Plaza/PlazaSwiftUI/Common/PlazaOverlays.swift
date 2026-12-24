import PlazaDesignSystem
import Shared
import SwiftUI

extension View {
    /// Renders a ViewModel's overlay layer (ADR-017) — SwiftUI twin of Compose `ScreenOverlays`:
    /// a blocking loading indicator and system alerts for the common dialogs.
    /// Lives in the app, not in PlazaDesignSystem: it needs the Kotlin `Shared` types.
    ///
    /// - `onDismiss`: the user closed a message dialog (OK) — pass `model.dismiss`.
    /// - `onAction`: the user pressed a button of a blocking load dialog (`LoadFailed`, `NotFound`) — pass
    ///   `model.onDialogAction`. Those dialogs close only through their buttons, so there is no default: a screen
    ///   that forgot it would be stuck behind an alert whose buttons do nothing.
    ///
    /// A screen's own `ScreenDialogFeatureDialog`s are not handled here: add an `.alert` for them with
    /// `isPresented: overlays.presents(MyDialog.self, onDismiss: …)`.
    func plazaOverlays(
        _ overlays: ScreenOverlays,
        onDismiss: @escaping (any ScreenDialog) -> Void,
        onAction: @escaping (any ScreenDialog, ScreenDialogAction) -> Void
    ) -> some View {
        modifier(PlazaOverlaysModifier(overlays: overlays, onDismiss: onDismiss, onAction: onAction))
    }
}

extension ScreenOverlays {
    /// For the `.alert(isPresented:)` of a feature's own dialog: true while a `Dialog` is on top. SwiftUI writes `false`
    /// on any button of the alert, so the dialog is closed in Kotlin whatever the user chose.
    func presents<Dialog: ScreenDialog>(
        _ type: Dialog.Type,
        onDismiss: @escaping (any ScreenDialog) -> Void
    ) -> Binding<Bool> {
        Binding(
            get: { self.dialog is Dialog },
            set: { isPresented in
                if !isPresented, let dialog = self.dialog as? Dialog { onDismiss(dialog) }
            }
        )
    }
}

private struct PlazaOverlaysModifier: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let onAction: (any ScreenDialog, ScreenDialogAction) -> Void

    func body(content: Content) -> some View {
        let alert = overlays.dialog.flatMap(CommonAlert.init)
        content
            .overlay {
                if overlays.isLoading {
                    LoadingOverlay()
                }
            }
            // `isPresented` turns false when the user taps a button. A message dialog is closed there; a blocking
            // one is closed by its action (the ViewModel removes it), so it is not reported twice.
            .alert(
                alert?.title ?? Text(verbatim: ""),
                isPresented: Binding(
                    get: { alert != nil },
                    set: { isPresented in
                        if !isPresented, alert?.isBlocking == false, let dialog = overlays.dialog { onDismiss(dialog) }
                    }
                ),
                actions: { actions(for: alert) },
                message: { alert?.body }
            )
    }

    @ViewBuilder
    private func actions(for alert: CommonAlert?) -> some View {
        if let alert, let dialog = overlays.dialog {
            switch alert.buttons {
            case .ok:
                Button("OK", role: .cancel) {}
            case .load(let canRetry, let canGoBack):
                if canGoBack {
                    Button("Go back", role: .cancel) { onAction(dialog, .back) }
                }
                if canRetry {
                    Button("Try again") { onAction(dialog, .retry) }
                }
            }
        }
    }
}

/// Copy and buttons of a common dialog. The Kotlin dialog carries data only; the text lives here (ADR-009).
private struct CommonAlert {
    enum Buttons {
        case ok
        case load(canRetry: Bool, canGoBack: Bool)
    }

    let title: Text
    let body: Text
    let buttons: Buttons

    var isBlocking: Bool {
        if case .load = buttons { true } else { false }
    }

    nonisolated init?(_ dialog: any ScreenDialog) {
        switch onEnum(of: dialog) {
        case .generalError:
            title = Text("Something went wrong")
            body = Text("Please try again.")
            buttons = .ok
        case .noInternet:
            title = Text("No internet connection")
            body = Text("Check your connection and try again.")
            buttons = .ok
        case .loadFailed(let loadFailed):
            if loadFailed.isNoConnection {
                title = Text("No internet connection")
                body = Text("Check your connection and try again.")
            } else {
                title = Text("Something went wrong")
                body = Text("Please try again.")
            }
            buttons = .load(canRetry: true, canGoBack: loadFailed.canGoBack)
        case .notFound:
            title = Text("Not found")
            body = Text("It may have been deleted on another device.")
            buttons = .load(canRetry: false, canGoBack: true)
        case .featureDialog:
            return nil
        }
    }
}

/// Not dismissable and blocks touches: it goes away when the work finishes (`launchWithLoading` guarantees that).
private struct LoadingOverlay: View {
    var body: some View {
        ZStack {
            Color.black.opacity(0.2).ignoresSafeArea()
            ProgressView()
                .controlSize(.large)
                .padding(PlazaSpacing.lg)
                .background(.regularMaterial, in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("Loading"))
        .accessibilityAddTraits(.isModal)
    }
}
