import PlazaDesignSystem
import Shared
import SwiftUI

typealias IntroModel = KotlinScreenModel<IntroUiState, any IntroIntent, any IntroEffect>

/// The start screen while signed out (ADR-040) — the twin of Compose `IntroRoute`.
struct IntroView: View {
    @State private var model: IntroModel?

    var body: some View {
        IntroScreen(send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Replace the saved data?"),
                isPresented: (model?.overlays ?? .empty).presents(
                    IntroDialogConfirmDemo.self,
                    onDismiss: { model?.dismiss($0) }
                )
            ) {
                Button("Erase and open the demo", role: .destructive) { model?.send(IntroIntentDemoConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("The last account’s groups, budget and unsent messages are still on this phone. The demo erases them. To keep them, log in to that account instead.")
            }
            .task {
                let model = model ?? IntroModel { ViewModels.shared.intro(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

struct IntroScreen: View {
    let send: (any IntroIntent) -> Void

    var body: some View {
        // Fills the screen, and scrolls only when large text doesn't fit.
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: PlazaSpacing.xl) {
                    Spacer()
                    brand
                    Spacer()
                    choices
                }
                .padding(PlazaSpacing.md)
                .frame(maxWidth: .infinity, minHeight: geometry.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .background(Color.plazaBgCanvas.ignoresSafeArea())
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button("Settings", systemImage: "gearshape") { send(IntroIntentSettingsClicked.shared) }
            }
        }
    }

    private var brand: some View {
        VStack(spacing: PlazaSpacing.sm) {
            PlazaMark()
                .padding(.bottom, PlazaSpacing.lg)
            Text(verbatim: "Plaza")
                .plazaTextStyle(.display)
                .foregroundStyle(Color.plazaTextPrimary)
                .accessibilityAddTraits(.isHeader)
            Text("Banking, budget and bills with friends in one app.")
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
                .multilineTextAlignment(.center)
        }
    }

    private var choices: some View {
        VStack(spacing: PlazaSpacing.sm) {
            Button("Log in") { send(IntroIntentLogInClicked.shared) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            Button("Sign up") { send(IntroIntentSignUpClicked.shared) }
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
            Button("View demo") { send(IntroIntentDemoClicked.shared) }
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack { IntroScreen(send: { _ in }) }
}
