import Shared
import SwiftUI

typealias LockOfferModel = KotlinScreenModel<LockOfferUiState, any LockOfferIntent, any LockOfferEffect>

/// Right after sign-in: a PIN, or not now (ADR-042) — the twin of Compose `LockOfferRoute`.
struct LockOfferView: View {
    @State private var model: LockOfferModel?

    var body: some View {
        LockExplanation(
            title: Text("Protect Plaza with a PIN"),
            paragraphs: [
                Text("Plaza will ask for it when it starts and after 10 minutes without activity."),
                Text("Without a PIN you’ll be logged out after 10 minutes without activity. To get back in, you’ll need your password and a code from the email."),
            ],
            accept: Text("Create a PIN"),
            decline: Text("Later"),
            onAccept: { model?.send(LockOfferIntentCreatePinClicked.shared) },
            onDecline: { model?.send(LockOfferIntentLaterClicked.shared) }
        )
        // "Later" is the way back.
        .navigationBarBackButtonHidden()
        .task { model = model ?? LockOfferModel { ViewModels.shared.lockOffer(store: $0) } }
    }
}
