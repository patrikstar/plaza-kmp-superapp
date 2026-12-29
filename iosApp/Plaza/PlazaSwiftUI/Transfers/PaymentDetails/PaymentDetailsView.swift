import PlazaDesignSystem
import Shared
import SwiftUI

typealias PaymentDetailsModel = KotlinScreenModel<
    PaymentDetailsUiState, any PaymentDetailsIntent, any PaymentDetailsEffect
>

/// A payment to a person; its status follows the recipient's bank — the twin of Compose `PaymentDetailsRoute`.
struct PaymentDetailsView: View {
    let paymentId: String
    @State private var model: PaymentDetailsModel?

    var body: some View {
        PaymentDetailsScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? PaymentDetailsModel {
                    ViewModels.shared.paymentDetails(store: $0, paymentId: paymentId)
                }
                self.model = model
                await model.observe()
            }
    }
}

private extension PaymentDetailsUiState {
    static let loading = PaymentDetailsUiState(
        isLoading: true, status: .pending, amount: "", recipientName: "", recipientAccount: "", fromAccountName: "",
        purpose: nil, sentAt: nil, settledAt: nil, canSplit: false, splitGroupName: nil
    )
}

struct PaymentDetailsScreen: View {
    let state: PaymentDetailsUiState
    var refresh: PullToRefresh?
    let send: (any PaymentDetailsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Payment"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the payment")
        } else {
            List {
                Section { status }.plazaRowBackground()
                Section { lines }.plazaRowBackground()
                if state.canSplit || state.splitGroupName != nil {
                    Section {
                        Button(state.canSplit ? "Split with a group" : "Open the group") {
                            send(PaymentDetailsIntentSplitClicked.shared)
                        }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                        .plazaButtonRow()
                    }
                }
                Section {
                    Button("Done") { send(PaymentDetailsIntentDoneClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                        .plazaButtonRow()
                }
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
            .animation(.easeInOut(duration: PlazaMotion.base), value: state.status)
            .sensoryFeedback(trigger: state.status) { _, status in status == .completed ? .success : .error }
            .onChange(of: state.status) { _, status in
                AccessibilityNotification.Announcement("\(status.text). \(explanation)").post()
            }
        }
    }

    /// The status in words, never color alone (ADR-010).
    private var status: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            AmountText(state.amount, direction: .neutral, accessibilityLabel: state.amount, size: .hero)
            Text(verbatim: state.status.text)
                .plazaTextStyle(.label)
                .foregroundStyle(statusColor)
            if state.status == .pending {
                IndeterminateBar()
            }
            Text(verbatim: explanation)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
        }
    }

    private var statusColor: Color {
        switch state.status {
        case .pending, .held, .returned: .plazaTextSecondary
        case .completed: .plazaAmountPositive
        case .rejectedAccountClosed: .plazaAmountNegative
        }
    }

    private var explanation: String {
        switch state.status {
        case .pending: String(localized: "The recipient’s bank is processing the payment.")
        case .held:
            String(
                localized: "Plaza holds the money until the purchase is over. Then it goes to \(state.recipientName), or comes back to you."
            )
        case .completed: String(localized: "The money is on the recipient’s account.")
        case .rejectedAccountClosed:
            String(localized: "The recipient’s account is closed. The money is back on \(state.fromAccountName).")
        case .returned:
            String(localized: "The purchase was cancelled. The money is back on \(state.fromAccountName).")
        }
    }

    @ViewBuilder
    private var lines: some View {
        ValueRow(title: PaymentText.to, value: state.recipientName)
        ValueRow(title: PaymentText.account, value: state.recipientAccount)
        ValueRow(title: PaymentText.from, value: state.fromAccountName)
        if let purpose = state.purpose { ValueRow(title: PaymentText.purpose, value: purpose) }
        if let sentAt = state.sentAt { ValueRow(title: Text("Sent"), value: sentAt.text) }
        if let settledAt = state.settledAt { ValueRow(title: Text("Settled"), value: settledAt.text) }
        if let group = state.splitGroupName { ValueRow(title: Text("In Split"), value: group) }
    }
}

/// Work without a known end. The system has only a spinner for that: its linear `ProgressView` needs a value.
private struct IndeterminateBar: View {
    @State private var isAtEnd = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        if reduceMotion {
            ProgressView()
        } else {
            GeometryReader { geometry in
                Capsule()
                    .fill(Color.plazaBrandPrimary)
                    .frame(width: geometry.size.width / 3)
                    .offset(x: isAtEnd ? geometry.size.width : -geometry.size.width / 3)
            }
            .frame(height: 4)
            .background(Color.plazaSurfaceMuted)
            .clipShape(Capsule())
            .accessibilityHidden(true)
            .onAppear {
                withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: false)) { isAtEnd = true }
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        PaymentDetailsScreen(
            state: PaymentDetailsUiState(
                isLoading: false, status: .pending, amount: "₴ 1 200,00", recipientName: "Olena Kovalenko",
                recipientAccount: "UA32 … 9876", fromAccountName: "Regular account", purpose: "Split · Weekend in Lviv",
                sentAt: LocalTimeUi(year: 2026, month: 12, day: 20, hour: 14, minute: 5), settledAt: nil,
                canSplit: false, splitGroupName: nil
            ),
            send: { _ in }
        )
    }
}
