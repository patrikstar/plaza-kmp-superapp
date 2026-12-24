import PlazaDesignSystem
import Shared
import SwiftUI

typealias RatesModel = KotlinScreenModel<RatesUiState, any RatesIntent, any RatesEffect>

/// Exchange rates with a converter (ADR-023) — the twin of Compose `RatesRoute`.
struct RatesView: View {
    @State private var model: RatesModel?

    var body: some View {
        RatesScreen(state: model?.state ?? .loading, onRefresh: refresh, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? RatesModel { ViewModels.shared.rates(store: $0) }
                self.model = model
                await model.observe()
            }
    }

    /// The system's spinner stays for as long as this function runs.
    private func refresh() async {
        guard let model else { return }
        model.send(RatesIntentRefreshPulled.shared)
        for await state in model.viewModel.state where !state.isRefreshing {
            break
        }
    }
}

private extension RatesUiState {
    static let loading = RatesUiState(
        isLoading: true, baseCode: "", amountInput: "", amountError: nil, rows: [], isStale: false, isRefreshing: false
    )
}

struct RatesScreen: View {
    let state: RatesUiState
    let onRefresh: () async -> Void
    let send: (any RatesIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Exchange rates"))
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading rates")
        } else {
            List {
                AmountSection(state: state, send: send)
                rates
            }
            .plazaListStyle()
            .refreshable { await onRefresh() }
        }
    }

    @ViewBuilder
    private var rates: some View {
        if state.rows.isEmpty {
            ContentUnavailableView(
                "No rates",
                systemImage: "arrow.left.arrow.right",
                description: Text("Pull down to load them again.")
            )
            .plazaButtonRow()
        } else {
            Section {
                ForEach(state.rows, id: \.code) { row in
                    PlazaListRow(
                        title: Text(verbatim: row.code),
                        subtitle: Text(verbatim: "1 \(state.baseCode) = \(row.rate) \(row.code)")
                    ) {
                        if let converted = row.converted {
                            AmountText(
                                converted,
                                direction: .neutral,
                                accessibilityLabel: String(localized: "\(row.code) gives \(converted)")
                            )
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
            } footer: {
                Text("Rates: central banks, via Frankfurter. Indicative, not for trading.")
            }
            .plazaRowBackground()
        }
    }
}

/// Created when the content is there, so the local text starts with Kotlin's amount.
private struct AmountSection: View {
    let state: RatesUiState
    let send: (any RatesIntent) -> Void

    @State private var amount: String
    @FocusState private var isFocused: Bool

    init(state: RatesUiState, send: @escaping (any RatesIntent) -> Void) {
        self.state = state
        self.send = send
        _amount = State(initialValue: state.amountInput)
    }

    var body: some View {
        Section {
            HStack {
                TextField("Amount", text: $amount.onSet { send(RatesIntentAmountChanged(text: $0)) })
                    .keyboardType(.decimalPad)
                    .focused($isFocused)
                Button { send(RatesIntentBaseClicked.shared) } label: {
                    HStack(spacing: PlazaSpacing.xxs) {
                        Text(verbatim: state.baseCode)
                        Image(systemName: "chevron.up.chevron.down").font(.footnote)
                    }
                }
                .buttonStyle(.borderless)
                .accessibilityLabel(Text("Change currency, now \(state.baseCode)"))
            }
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let error = state.amountError { FieldErrorText(error.message) }
                if state.isStale {
                    Text("Couldn’t update the rates. Showing the last ones loaded.")
                        .foregroundStyle(Color.plazaStatusWarning)
                }
            }
        }
        .plazaRowBackground()
        .toolbar {
            // The number pad has no Return key, and here it would hide most of the list.
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") { isFocused = false }
            }
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        RatesScreen(
            state: RatesUiState(
                isLoading: false, baseCode: "EUR", amountInput: "100", amountError: nil,
                rows: [
                    RateRow(code: "USD", rate: "1.071", converted: "$107.10"),
                    RateRow(code: "UAH", rate: "48.498", converted: "₴4,849.80"),
                ],
                isStale: true, isRefreshing: false
            ),
            onRefresh: {}, send: { _ in }
        )
    }
}
