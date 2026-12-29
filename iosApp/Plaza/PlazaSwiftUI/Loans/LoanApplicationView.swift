import PlazaDesignSystem
import Shared
import SwiftUI

typealias LoanApplicationModel = KotlinScreenModel<
    LoanApplicationUiState, any LoanApplicationIntent, any LoanApplicationEffect
>

/// The bank's answer to an application, and mine to its offer (ADR-055) — the twin of Compose `LoanApplicationRoute`.
struct LoanApplicationView: View {
    let route: LoansRouteApplication
    @State private var model: LoanApplicationModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        LoanApplicationScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(OfferAlerts(
                overlays: overlays,
                onDecline: { model?.send(LoanApplicationIntentDeclineConfirmed.shared) },
                onDismiss: { model?.dismiss($0) }
            ))
            .task {
                let model = model ?? LoanApplicationModel { ViewModels.shared.loanApplication(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension LoanApplicationUiState {
    static let loading = LoanApplicationUiState(
        isLoading: true, amount: "", months: 0, rate: "", cost: nil, sentOn: nil, answer: nil
    )
}

private struct OfferAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onDecline: () -> Void
    let onDismiss: (any ScreenDialog) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Decline the offer?"),
                isPresented: overlays.presents(LoanApplicationDialogConfirmDecline.self, onDismiss: onDismiss)
            ) {
                Button("Decline", role: .destructive, action: onDecline)
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("It can’t be brought back, but you can apply again.")
            }
            .alert(
                Text("The offer is no longer open"),
                isPresented: overlays.presents(LoanApplicationDialogOfferGone.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("It was answered already, or its time is over.")
            }
            .alert(
                Text("A payment is overdue"),
                isPresented: overlays.presents(LoanApplicationDialogOverdueLoan.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Pay your other loan first, and then take this one.")
            }
            .alert(
                Text("No account for the money"),
                isPresented: overlays.presents(LoanApplicationDialogNoAccount.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Open an account in this currency first.")
            }
    }
}

struct LoanApplicationScreen: View {
    let state: LoanApplicationUiState
    var refresh: PullToRefresh?
    let send: (any LoanApplicationIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Application"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if !state.isLoading, let answer = state.answer {
            List {
                Section { AnswerCard(answer: answer) }.plazaRowBackground()
                if let offer = answer as? LoanAnswerUiOffer {
                    Section { LoanCostRows(cost: offer.cost, rate: state.rate) }.plazaRowBackground()
                }
                actions(for: answer)
                Section { request }.plazaRowBackground()
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
            .listSectionSpacing(.compact)
            .onChange(of: answer.title) {
                AccessibilityNotification.Announcement("\(answer.title). \(answer.explanation)").post()
            }
            .sensoryFeedback(trigger: answer.title) { _, _ in answer is LoanAnswerUiApproved ? .success : nil }
        } else {
            ProgressView("Loading the application")
        }
    }

    @ViewBuilder
    private func actions(for answer: any LoanAnswerUi) -> some View {
        switch onEnum(of: answer) {
        case .pending:
            EmptyView()
        case .approved:
            mainButton(String(localized: "Open the loan"), LoanApplicationIntentOpenLoanClicked.shared)
        case .offer(let offer):
            Section {
                VStack(spacing: PlazaSpacing.xs) {
                    Button("Take \(offer.amount)") { send(LoanApplicationIntentAcceptClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    Button("Decline") { send(LoanApplicationIntentDeclineClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                }
                .plazaButtonRow()
            }
        case .rejected, .declined, .expired:
            mainButton(String(localized: "Apply again"), LoanApplicationIntentApplyAgainClicked.shared)
        }
    }

    private func mainButton(_ title: String, _ intent: any LoanApplicationIntent) -> some View {
        Section {
            Button(title) { send(intent) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .plazaButtonRow()
        }
    }

    @ViewBuilder
    private var request: some View {
        ValueRow(title: Text("You asked for"), value: state.amount)
        ValueRow(title: Text("For how long"), value: monthsText(state.months))
        ValueRow(title: Text("Rate"), value: String(localized: "\(state.rate) a year"))
        if let cost = state.cost { ValueRow(title: Text("Every month"), value: cost.monthly) }
        if let sentOn = state.sentOn { ValueRow(title: Text("Sent"), value: sentOn.longText) }
    }
}

/// In words, never color alone (ADR-010).
private struct AnswerCard: View {
    let answer: any LoanAnswerUi

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            HStack(spacing: PlazaSpacing.sm) {
                Text(verbatim: answer.title)
                    .plazaTextStyle(.title)
                    .foregroundStyle(color)
                if answer is LoanAnswerUiPending { ProgressView() }
            }
            if let offer = answer as? LoanAnswerUiOffer {
                AmountText(offer.amount, direction: .neutral, accessibilityLabel: offer.amount, size: .hero)
            }
            Text(verbatim: answer.explanation)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
        }
    }

    private var color: Color {
        switch onEnum(of: answer) {
        case .approved: .plazaAmountPositive
        case .rejected: .plazaAmountNegative
        case .pending, .offer, .declined, .expired: .plazaTextPrimary
        }
    }
}

private extension LoanAnswerUi {
    var title: String {
        switch onEnum(of: self) {
        case .pending: String(localized: "The bank is deciding")
        case .approved: String(localized: "Approved")
        case .offer: String(localized: "The bank offers less")
        case .rejected: String(localized: "Not approved")
        case .declined: String(localized: "You declined the offer")
        case .expired: String(localized: "The offer is over")
        }
    }

    var explanation: String {
        switch onEnum(of: self) {
        case .pending:
            String(localized: "It takes a few seconds. You can leave this screen: the answer will be on the main one.")
        case .approved: String(localized: "The money is on your account.")
        case .offer(let offer):
            String(localized: "For your income it can lend this much. The offer is open until \(offer.endsOn.shortText).")
        case .rejected(let rejected): rejected.reason.text
        case .declined: String(localized: "No loan was opened.")
        case .expired: String(localized: "There was no answer in time, and no loan was opened.")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        LoanApplicationScreen(
            state: LoanApplicationUiState(
                isLoading: false, amount: "₴ 60 000,00", months: 12, rate: "24%",
                cost: nil,
                sentOn: DateUi(year: 2026, month: 12, day: 29),
                answer: LoanAnswerUiOffer(
                    amount: "₴ 42 000,00", cost: LoanCostUi(monthly: "₴ 3 971,51", total: "₴ 47 658,06"),
                    endsOn: DateUi(year: 2027, month: 1, day: 5)
                )
            ),
            send: { _ in }
        )
    }
}
