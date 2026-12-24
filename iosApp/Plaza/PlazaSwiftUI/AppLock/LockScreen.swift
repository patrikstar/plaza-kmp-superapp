import PlazaDesignSystem
import Shared
import SwiftUI
import UIKit

/// Covers the whole app. The system's biometric prompt opens by itself each time the app comes to the front.
struct LockScreen: View {
    let state: LockUiState
    let send: (any LockIntent) -> Void

    @State private var biometrics = Biometrics.available
    /// How many times the app has come back while it was locked.
    @State private var returnCount = 0

    var body: some View {
        let usable = state.isBiometricsOn ? biometrics : nil
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: PlazaSpacing.lg) {
                    PlazaMark()
                    PinPad(
                        title: Text("Enter your PIN"),
                        pin: state.pin,
                        biometrics: usable,
                        onDigit: { send(LockIntentDigitClicked(digit: $0)) },
                        onBackspace: { send(LockIntentBackspaceClicked.shared) },
                        onBiometrics: { Task { await askBiometrics() } }
                    )
                    Button("Forgot PIN?") { send(LockIntentForgotPinClicked.shared) }
                }
                .padding(PlazaSpacing.md)
                // In the middle, and scrollable where large text needs more than the screen.
                .frame(maxWidth: .infinity, minHeight: geometry.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .background(Color.plazaBgCanvas.ignoresSafeArea())
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
            // The person may have turned it on or off in the system settings.
            biometrics = Biometrics.available
            returnCount += 1
        }
        // Per return, not per `didBecomeActive`: closing the prompt activates the app, and it would open again for ever.
        .task(id: returnCount) {
            guard state.isBiometricsOn, biometrics != nil else { return }
            await waitUntilActive()
            if !Task.isCancelled { await askBiometrics() }
        }
    }

    private func askBiometrics() async {
        if await Biometrics.ask() { send(LockIntentBiometricsAccepted.shared) }
    }

    /// iOS shows no prompt over an app that is still on its way to the front.
    private func waitUntilActive() async {
        guard UIApplication.shared.applicationState != .active else { return }
        for await _ in NotificationCenter.default.notifications(named: UIApplication.didBecomeActiveNotification) {
            return
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    LockScreen(
        state: LockUiState(
            stage: .locked, secondsLeft: 0, hasPin: true, isBiometricsOn: false,
            pin: PinEntry(enteredDigits: 2, length: 4, error: nil)
        ),
        send: { _ in }
    )
}
