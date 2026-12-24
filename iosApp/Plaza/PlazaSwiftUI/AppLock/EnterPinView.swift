import PlazaDesignSystem
import Shared
import SwiftUI

typealias EnterPinModel = KotlinScreenModel<EnterPinUiState, any EnterPinIntent, any EnterPinEffect>

/// Creates, changes or removes the PIN — the twin of Compose `EnterPinRoute`.
struct EnterPinView: View {
    let goal: PinGoal
    @State private var model: EnterPinModel?

    var body: some View {
        ZStack {
            if let model {
                EnterPinScreen(state: model.state, biometrics: Biometrics.available) { model.send($0) }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .plazaScreen(title: Text("PIN"), isCompact: true)
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? EnterPinModel { ViewModels.shared.enterPin(store: $0, goal: goal) }
            self.model = model
            model.send(EnterPinIntentBiometricsChecked(isAvailable: Biometrics.available != nil))
            await model.observe()
        }
    }
}

struct EnterPinScreen: View {
    let state: EnterPinUiState
    let biometrics: Biometrics?
    let send: (any EnterPinIntent) -> Void

    var body: some View {
        if state.step == .offerBiometrics {
            let name = biometrics?.name ?? ""
            LockExplanation(
                title: Text("Open Plaza faster"),
                paragraphs: [Text("Use \(name) instead of the PIN. The PIN still works.")],
                accept: Text("Turn on"),
                decline: Text("Not now"),
                onAccept: turnOnBiometrics,
                onDecline: { send(EnterPinIntentBiometricsDeclined.shared) }
            )
        } else {
            ScrollView {
                PinPad(
                    title: title,
                    pin: state.pin,
                    onDigit: { send(EnterPinIntentDigitClicked(digit: $0)) },
                    onBackspace: { send(EnterPinIntentBackspaceClicked.shared) }
                )
                .padding(PlazaSpacing.md)
                .frame(maxWidth: .infinity)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }

    private var title: Text {
        switch state.step {
        case .current: Text("Enter your current PIN")
        case .theNew: Text("Create a 4-digit PIN")
        case .repeat: Text("Repeat the PIN")
        case .offerBiometrics: Text("Open Plaza faster")
        }
    }

    /// Asked once here too, so nobody turns on something that doesn't open anything.
    private func turnOnBiometrics() {
        Task {
            if await Biometrics.ask() { send(EnterPinIntentBiometricsAccepted.shared) }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    EnterPinScreen(
        state: EnterPinUiState(step: .theNew, pin: PinEntry(enteredDigits: 1, length: 4, error: nil)),
        biometrics: nil, send: { _ in }
    )
}
