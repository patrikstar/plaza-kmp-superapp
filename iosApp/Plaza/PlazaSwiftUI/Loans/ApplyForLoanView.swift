import PlazaDesignSystem
import Shared
import SwiftUI

typealias ApplyForLoanModel = KotlinScreenModel<ApplyForLoanUiState, any ApplyForLoanIntent, any ApplyForLoanEffect>

/// The application form (ADR-055) — the twin of Compose `ApplyForLoanRoute`.
struct ApplyForLoanView: View {
    @State private var model: ApplyForLoanModel?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        ApplyForLoanScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("Not possible now"),
                isPresented: overlays.presents(ApplyForLoanDialogNotPossibleNow.self) { model?.dismiss($0) }
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Something has changed since you opened the form. See what is in the way.")
            }
            .task {
                let model = model ?? ApplyForLoanModel { ViewModels.shared.applyForLoan(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension ApplyForLoanUiState {
    static let loading = ApplyForLoanUiState(
        isLoading: true, currencies: [], currencyCode: "", terms: nil, monthChoices: [], months: 0, employment: nil,
        cost: nil, obstacle: nil, lastRejection: nil, amountError: nil, isAmountOutOfLimits: false, incomeError: nil,
        isEmploymentMissing: false, repaid: []
    )
}

struct ApplyForLoanScreen: View {
    let state: ApplyForLoanUiState
    let send: (any ApplyForLoanIntent) -> Void

    @State private var amount = ""
    @State private var income = ""

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Loan application"), isCompact: true)
            .plazaBottomActions(isVisible: state.canApply) {
                Button("Send the application") { send(ApplyForLoanIntentApplyClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the terms")
        } else {
            Form {
                currencySection
                if let obstacle = state.obstacle {
                    obstacleSection(obstacle)
                } else {
                    if let rejection = state.lastRejection { rejectionSection(rejection) }
                    amountSection
                    if let cost = state.cost {
                        Section { LoanCostRows(cost: cost, rate: state.terms?.rate ?? "") }.plazaRowBackground()
                    }
                    incomeSection
                }
                if !state.repaid.isEmpty { repaidSection }
            }
            .plazaListStyle()
            .scrollDismissesKeyboard(.interactively)
        }
    }

    private var currencySection: some View {
        Section {
            Picker("Currency", selection: Binding(
                get: { state.currencyCode },
                set: { send(ApplyForLoanIntentCurrencySelected(currencyCode: $0)) }
            )) {
                ForEach(state.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .plazaButtonRow()
        }
    }

    private func obstacleSection(_ obstacle: LoanObstacle) -> some View {
        Section {
            VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                Text(verbatim: obstacle.text)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                Button(obstacle.actionText) { send(ApplyForLoanIntentObstacleClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
        }
        .plazaRowBackground()
    }

    private func rejectionSection(_ rejection: LastRejectionUi) -> some View {
        Section {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text("Application of \(rejection.sentOn.shortText) wasn’t approved")
                    .plazaTextStyle(.rowTitle)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: rejection.reason.text)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            .accessibilityElement(children: .combine)
        }
        .plazaRowBackground()
    }

    private var amountSection: some View {
        Section {
            AmountField(
                title: "How much you need",
                text: $amount.onSet { send(ApplyForLoanIntentAmountChanged(amount: $0)) },
                currencyCode: state.currencyCode
            )
            Picker("For how long", selection: Binding(
                get: { state.months },
                set: { send(ApplyForLoanIntentMonthsSelected(months: $0)) }
            )) {
                ForEach(state.monthChoices.map(\.int32Value), id: \.self) { Text(verbatim: monthsText($0)).tag($0) }
            }
        } footer: {
            if let error = state.amountError {
                FieldErrorText(error.message)
            } else if let terms = state.terms {
                let limits = String(localized: "From \(terms.min) to \(terms.max)")
                if state.isAmountOutOfLimits { FieldErrorText(limits) } else { Text(verbatim: limits) }
            }
        }
        .plazaRowBackground()
    }

    private var incomeSection: some View {
        Section {
            AmountField(
                title: "Income a month",
                text: $income.onSet { send(ApplyForLoanIntentIncomeChanged(income: $0)) },
                currencyCode: state.currencyCode
            )
            Picker("What you do", selection: Binding(
                get: { state.employment },
                set: { if let choice = $0 { send(ApplyForLoanIntentEmploymentSelected(employment: choice)) } }
            )) {
                if state.employment == nil { Text("Choose").tag(LoanEmploymentUi?.none) }
                ForEach(LoanEmploymentUi.allCases, id: \.self) {
                    Text(verbatim: $0.text).tag(LoanEmploymentUi?.some($0))
                }
            }
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let error = state.incomeError { FieldErrorText(error.message) }
                if state.isEmploymentMissing { FieldErrorText(String(localized: "Choose one")) }
                Text("If the bank approves it, the money comes to your account at once.")
            }
        }
        .plazaRowBackground()
    }

    private var repaidSection: some View {
        Section {
            ForEach(state.repaid, id: \.id) { loan in
                Button { send(ApplyForLoanIntentRepaidLoanClicked(loanId: loan.id)) } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 0) {
                            Text(verbatim: loan.amount)
                                .plazaTextStyle(.rowTitle)
                                .foregroundStyle(Color.plazaTextPrimary)
                            Text("Repaid \(loan.repaidOn.longText)")
                                .plazaTextStyle(.caption)
                                .foregroundStyle(Color.plazaTextSecondary)
                        }
                        Spacer(minLength: 0)
                        DisclosureChevron()
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        } header: {
            Text("Repaid loans").textCase(nil)
        }
        .plazaRowBackground()
    }
}

private extension LoanObstacle {
    var text: String {
        switch self {
        case .noAccount: String(localized: "Open an account in this currency first: the money comes to it.")
        case .loanOpen:
            String(localized: "You already have a loan in this currency. Once it is repaid, you can apply for another one.")
        case .applicationOpen: String(localized: "Your application in this currency isn’t finished yet.")
        }
    }

    var actionText: String {
        switch self {
        case .noAccount: String(localized: "Open an account")
        case .loanOpen: String(localized: "Open the loan")
        case .applicationOpen: String(localized: "Open the application")
        }
    }
}

/// What a loan costs, with its rate a year.
struct LoanCostRows: View {
    let cost: LoanCostUi
    let rate: String

    var body: some View {
        LabeledAmount(
            label: String(localized: "Every month"), formattedAmount: cost.monthly, direction: .neutral, size: .hero,
            alignment: .leading
        )
        ValueRow(title: Text("To pay back in all"), value: cost.total)
        ValueRow(title: Text("Rate"), value: String(localized: "\(rate) a year"))
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ApplyForLoanScreen(
            state: ApplyForLoanUiState(
                isLoading: false, currencies: ["UAH", "EUR", "USD"], currencyCode: "UAH",
                terms: LoanTermsUi(rate: "24%", min: "₴ 5 000,00", max: "₴ 500 000,00"), monthChoices: [6, 12, 24, 36],
                months: 12, employment: .employed, cost: LoanCostUi(monthly: "₴ 5 673,58", total: "₴ 68 082,91"),
                obstacle: nil,
                lastRejection: LastRejectionUi(reason: .incomeTooLow, sentOn: DateUi(year: 2026, month: 12, day: 20)),
                amountError: nil, isAmountOutOfLimits: false, incomeError: .required, isEmploymentMissing: false,
                repaid: [RepaidLoanItem(id: "1", amount: "₴ 20 000,00", repaidOn: DateUi(year: 2026, month: 9, day: 1))]
            ),
            send: { _ in }
        )
    }
}
