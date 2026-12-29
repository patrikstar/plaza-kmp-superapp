import PlazaDesignSystem
import Shared
import SwiftUI

typealias SubscriptionListModel = KotlinScreenModel<
    SubscriptionListUiState, any SubscriptionListIntent, any SubscriptionListEffect
>

/// What I pay for, what it adds up to, and what is next (ADR-052) — the twin of Compose `SubscriptionListRoute`.
struct SubscriptionListView: View {
    @State private var model: SubscriptionListModel?

    var body: some View {
        SubscriptionListScreen(state: model?.state ?? .loading, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? SubscriptionListModel { ViewModels.shared.subscriptions(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SubscriptionListUiState {
    static let loading = SubscriptionListUiState(isLoading: true, totals: nil, soon: [], later: [])
}

struct SubscriptionListScreen: View {
    let state: SubscriptionListUiState
    var refresh: PullToRefresh?
    let send: (any SubscriptionListIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Subscriptions"))
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button("Add subscription") { send(SubscriptionListIntentAddClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading subscriptions")
        } else if state.isEmpty {
            ContentUnavailableView(
                "No subscriptions yet",
                systemImage: "arrow.triangle.2.circlepath",
                description: Text("Add what you pay for regularly: you will see what it adds up to and what is next.")
            )
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            List {
                Section { TotalsRow(totals: state.totals) }
                    .plazaRowBackground()
                if !state.soon.isEmpty {
                    Section("Soon") { rows(state.soon) }
                        .plazaRowBackground()
                }
                if !state.later.isEmpty {
                    Section {
                        rows(state.later)
                    } header: {
                        state.soon.isEmpty ? Text("All subscriptions") : Text("Later")
                    }
                    .plazaRowBackground()
                }
                Section {} footer: {
                    Text("Plaza neither renews nor cancels anything with the service itself.")
                }
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
        }
    }

    private func rows(_ items: [SubscriptionItem]) -> some View {
        ForEach(items, id: \.id) { item in
            Button { send(SubscriptionListIntentSubscriptionClicked(id: item.id)) } label: {
                SubscriptionRow(item: item)
            }
            .accessibilityHint(Text("Edit subscription"))
        }
    }
}

private struct SubscriptionRow: View {
    let item: SubscriptionItem

    var body: some View {
        let method = item.isPaidByCard ? String(localized: "by card") : nil
        let day = item.problem?.text ?? item.next.text
        PlazaListRow(
            title: Text(verbatim: item.name),
            subtitle: Text(verbatim: [day, item.period.text, method].compactMap(\.self).joined(separator: " · "))
        ) {
            ServiceMark(name: item.name, mark: item.mark)
        } trailing: {
            AmountText(item.amount, direction: .neutral, accessibilityLabel: item.amount)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: [description, method, item.problem?.text].compactMap(\.self).joined(separator: ", ")))
    }

    private var description: String {
        String(localized: "\(item.name), \(item.amount) \(item.period.text), next payment: \(item.next.text)")
    }
}

private struct TotalsRow: View {
    let totals: TotalsUi?

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
            LabeledAmount(
                label: String(localized: "Per month"),
                formattedAmount: totals.map { text($0.monthly, isConverted: $0.isConverted) } ?? String(localized: "Counting…"),
                direction: .neutral,
                // Several currencies wouldn't fit in the large type.
                size: totals?.monthly.count == 1 ? .hero : .row,
                alignment: .leading
            )
            if let totals {
                Text("\(text(totals.yearly, isConverted: totals.isConverted)) per year")
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
                if totals.isConverted {
                    Text("Other currencies are converted at today's rate.")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
            }
        }
    }

    private func text(_ amounts: [String], isConverted: Bool) -> String {
        amounts.map { isConverted ? "≈ \($0)" : $0 }.joined(separator: " + ")
    }
}

private extension SubscriptionListUiState {
    static let preview = SubscriptionListUiState(
        isLoading: false,
        totals: TotalsUi(monthly: ["₴ 1 214,50"], yearly: ["₴ 14 574,00"], isConverted: true),
        soon: [
            SubscriptionItem(
                id: "1", name: "Netflix", amount: "€ 9,99", period: .month,
                next: PaymentDayUi(daysLeft: 0, day: 26, month: 12, year: 2026, isThisYear: true),
                mark: ServiceMarkUi(serviceId: "netflix", color: 0xE50914), isPaidByCard: false, problem: nil
            ),
            SubscriptionItem(
                id: "2", name: "Gym", amount: "₴ 750,00", period: .month,
                next: PaymentDayUi(daysLeft: 4, day: 30, month: 12, year: 2026, isThisYear: true),
                mark: nil, isPaidByCard: true, problem: ProblemUi(reason: .notEnoughMoney, isRetried: true)
            ),
        ],
        later: [
            SubscriptionItem(
                id: "3", name: "iCloud+", amount: "$ 0,99", period: .year,
                next: PaymentDayUi(daysLeft: 40, day: 4, month: 2, year: 2027, isThisYear: false),
                mark: ServiceMarkUi(serviceId: "icloud-plus", color: 0x3693F3), isPaidByCard: false, problem: nil
            ),
        ]
    )
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack { SubscriptionListScreen(state: .preview, send: { _ in }) }
}
