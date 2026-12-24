import PlazaDesignSystem
import Shared
import SwiftUI

typealias LockSettingsModel = KotlinScreenModel<LockSettingsUiState, any LockSettingsIntent, any LockSettingsEffect>

/// The lock on or off, the PIN, Face ID — the twin of Compose `LockSettingsRoute`.
struct LockSettingsView: View {
    @State private var model: LockSettingsModel?

    var body: some View {
        LockSettingsScreen(
            state: model?.state ?? LockSettingsUiState(isLockOn: false, isBiometricsOn: false),
            biometrics: Biometrics.available,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? LockSettingsModel { ViewModels.shared.lockSettings(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct LockSettingsScreen: View {
    let state: LockSettingsUiState
    let biometrics: Biometrics?
    let send: (any LockSettingsIntent) -> Void

    /// Both switches only ask: the PIN or Face ID decides. A switch that was touched but not obeyed would keep showing the
    /// position it was moved to, so it is made anew after each touch.
    @State private var touchCount = 0

    var body: some View {
        Form {
            Section {
                Toggle("Lock Plaza with a PIN", isOn: Binding(
                    get: { state.isLockOn },
                    set: { _ in
                        touchCount += 1
                        send(LockSettingsIntentLockToggled.shared)
                    }
                ))
                .id(touchCount)
            } footer: {
                Group {
                    state.isLockOn
                        ? Text("Plaza asks for the PIN when it starts and after 10 minutes without activity.")
                        : Text("Now you’re logged out after 10 minutes without activity.")
                }
                .foregroundStyle(Color.plazaTextSecondary)
            }
            .plazaRowBackground()
            if state.isLockOn {
                Section {
                    if let biometrics {
                        Toggle(isOn: Binding(get: { state.isBiometricsOn }, set: { setBiometrics(isOn: $0) })) {
                            Text(verbatim: biometrics.name)
                        }
                        .id(touchCount)
                    }
                    Button("Change PIN") { send(LockSettingsIntentChangePinClicked.shared) }
                }
                .plazaRowBackground()
            }
        }
        .foregroundStyle(Color.plazaTextPrimary)
        .plazaListStyle()
        .plazaScreen(title: Text("PIN and biometrics"), isCompact: true)
    }

    /// Turning it on takes the person it belongs to.
    private func setBiometrics(isOn: Bool) {
        touchCount += 1
        Task {
            if isOn, await !Biometrics.ask() { return }
            send(LockSettingsIntentBiometricsToggled.shared)
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        LockSettingsScreen(
            state: LockSettingsUiState(isLockOn: true, isBiometricsOn: true), biometrics: .faceID, send: { _ in }
        )
    }
}
