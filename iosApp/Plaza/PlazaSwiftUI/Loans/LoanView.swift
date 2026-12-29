import PlazaDesignSystem
import Shared
import SwiftUI

typealias LoanModel = KotlinScreenModel<LoanUiState, any LoanIntent, any LoanEffect>

/// What is owed, every payment, and paying it back (ADR-055) — the twin of Compose `LoanRoute`.
struct LoanView: View {
    let route: LoansRouteLoan
    @State private var model: LoanModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        LoanScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(LoanAlerts(
                overlays: overlays,
                onPayOff: { model?.send(LoanIntentPayOffConfirmed.shared) },
                onDismiss: { model?.dismiss($0) }
            ))
            .task {
                let model = model ?? LoanModel { ViewModels.shared.loan(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

private extension LoanUiState {
    static let loading = LoanUiState(
        isLoading: true, status: .onSchedule, amount: "", owed: "", rate: "", startedOn: nil, next: nil, due: nil,
        payoff: "", payments: [], repaidOn: nil
    )
}

private struct LoanAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onPayOff: () -> Void
    let onDismiss: (any ScreenDialog) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Pay off the loan?"),
                isPresented: overlays.presents(LoanDialogConfirmPayOff.self, onDismiss: onDismiss)
            ) {
                Button("Pay off", action: onPayOff)
                Button("Cancel", role: .cancel) {}
            } message: {
                if let dialog = overlays.dialog as? LoanDialogConfirmPayOff {
                    if dialog.isNew {
                        Text("The amount has changed: now it is \(dialog.amount).")
                    } else {
                        Text("\(dialog.amount) will be taken from your account, and the loan will be repaid.")
                    }
                }
            }
            .alert(
                Text("Not enough money"),
                isPresented: overlays.presents(LoanDialogNotEnoughMoney.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Top up your account in the loan’s currency and try again.")
            }
    }
}

struct LoanScreen: View {
    let state: LoanUiState
    var refresh: PullToRefresh?
    let send: (any LoanIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Loan"), isCompact: true)
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the loan")
        } else {
            List {
                Section { summary }.plazaRowBackground()
                if state.canPayOff { buttons }
                Section {
                    ValueRow(title: Text("Amount"), value: state.amount)
                    ValueRow(title: Text("Rate"), value: String(localized: "\(state.rate) a year"))
                    if let startedOn = state.startedOn {
                        ValueRow(
                            title: Text(verbatim: String(localized: "loan.started", defaultValue: "Received")),
                            value: startedOn.longText
                        )
                    }
                }
                .plazaRowBackground()
                Section {
                    ForEach(state.payments, id: \.number) { PaymentRow(payment: $0) }
                } header: {
                    Text("Payments").textCase(nil)
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
            .listSectionSpacing(.compact)
            .sensoryFeedback(.success, trigger: state.status) { _, status in status == .repaid }
        }
    }

    /// In words, never color alone (ADR-010).
    private var summary: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            LabeledAmount(
                label: String(localized: "Left to pay back"), formattedAmount: state.owed, direction: .neutral, size: .hero,
                alignment: .leading
            )
            switch state.status {
            case .onSchedule:
                if let next = state.next {
                    Text("Next payment: \(next.amount), \(next.on.shortText)")
                }
            case .dueToday:
                Text("\(state.due ?? "") is due today. Put the money on your account, or pay now.")
                    .foregroundStyle(Color.plazaStatusWarning)
            case .overdue:
                if let next = state.next {
                    Text("Overdue since \(next.on.shortText)")
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaAmountNegative)
                }
                Text("To pay now: \(state.due ?? ""). The bank also tries every day to take it from your account.")
            case .repaid:
                if let repaidOn = state.repaidOn {
                    Text("Repaid on \(repaidOn.longText)")
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaAmountPositive)
                }
            }
        }
        .plazaTextStyle(.body)
        .foregroundStyle(Color.plazaTextPrimary)
    }

    private var buttons: some View {
        Section {
            VStack(spacing: PlazaSpacing.xs) {
                if let due = state.due {
                    Button("Pay \(due)") { send(LoanIntentPayDueClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                }
                Button("Pay off early") { send(LoanIntentPayOffClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
            }
            .plazaButtonRow()
        } footer: {
            Text("Payments are taken from your account in the loan’s currency on their day.")
        }
    }
}

private struct PaymentRow: View {
    let payment: LoanPaymentItem

    var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            VStack(alignment: .leading, spacing: 0) {
                Text(verbatim: payment.on.longText)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: "\(String(localized: "Payment \(Int(payment.number))")) · \(payment.status.text)")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(payment.status.color)
            }
            Spacer(minLength: 0)
            AmountText(payment.amount, direction: .neutral, accessibilityLabel: payment.amount)
        }
        .accessibilityElement(children: .combine)
    }
}

private extension LoanPaymentStatusUi {
    var text: String {
        switch self {
        case .planned: String(localized: "Planned")
        case .next: String(localized: "loan.payment.next", defaultValue: "Next")
        case .dueToday: String(localized: "Due today")
        case .overdue: String(localized: "Overdue")
        case .paid: String(localized: "loan.payment.paid", defaultValue: "Paid")
        }
    }

    var color: Color {
        switch self {
        case .overdue: .plazaAmountNegative
        case .dueToday: .plazaStatusWarning
        case .planned, .next, .paid: .plazaTextSecondary
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let payments = [LoanPaymentStatusUi.paid, .overdue, .dueToday, .planned].enumerated().map { index, status in
        LoanPaymentItem(
            number: Int32(index + 1), on: DateUi(year: 2027, month: Int32(index + 1), day: 5), amount: "₴ 5 673,58",
            status: status
        )
    }
    NavigationStack {
        LoanScreen(
            state: LoanUiState(
                isLoading: false, status: .overdue, amount: "₴ 60 000,00", owed: "₴ 51 052,84", rate: "24%",
                startedOn: DateUi(year: 2026, month: 12, day: 5), next: payments[1], due: "₴ 11 347,16",
                payoff: "₴ 51 100,00", payments: payments, repaidOn: nil
            ),
            send: { _ in }
        )
    }
}
