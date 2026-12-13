import PlazaDesignSystem
import Shared
import SwiftUI

extension View {
    /// Renders a ViewModel's overlay layer (ADR-017) — SwiftUI twin of Compose `ScreenOverlays`:
    /// a blocking loading indicator and system alerts for the common dialogs.
    /// Lives in the app, not in PlazaDesignSystem: it needs the Kotlin `Shared` types.
    ///
    /// A screen's own `ScreenDialogFeatureDialog`s are not handled here: add an `.alert`/`.sheet` for them that
    /// reads `overlays.dialog`.
    func plazaOverlays(_ overlays: ScreenOverlays, onDismiss: @escaping (any ScreenDialog) -> Void) -> some View {
        modifier(PlazaOverlaysModifier(overlays: overlays, onDismiss: onDismiss))
    }
}

private struct PlazaOverlaysModifier: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void

    func body(content: Content) -> some View {
        let message = overlays.dialog.flatMap(CommonDialogMessage.init)
        content
            .overlay {
                if overlays.isLoading {
                    LoadingOverlay()
                }
            }
            // `isPresented` turns false when the user taps OK; that is where the ViewModel is told.
            .alert(
                message?.title ?? Text(verbatim: ""),
                isPresented: Binding(
                    get: { message != nil },
                    set: { isPresented in
                        if !isPresented, let dialog = overlays.dialog { onDismiss(dialog) }
                    }
                ),
                actions: { Button("OK", role: .cancel) {} },
                message: { message?.body }
            )
    }
}

private struct CommonDialogMessage {
    let title: Text
    let body: Text

    nonisolated init?(_ dialog: any ScreenDialog) {
        switch onEnum(of: dialog) {
        case .generalError:
            title = Text("Something went wrong")
            body = Text("Please try again.")
        case .noInternet:
            title = Text("No internet connection")
            body = Text("Check your connection and try again.")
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
