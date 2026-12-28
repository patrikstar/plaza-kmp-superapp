import PlazaDesignSystem
import Shared
import SwiftUI

typealias ImportFromBankModel = KotlinScreenModel<
    ImportFromBankUiState, any ImportFromBankIntent, any ImportFromBankEffect
>

/// Card payments to move into the budget, each into the category of what it bought (ADR-029) — the twin of Compose
/// `ImportFromBankRoute`.
struct ImportFromBankView: View {
    @State private var model: ImportFromBankModel?
    @State private var toast: String?

    var body: some View {
        ImportFromBankScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaToast($toast)
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? ImportFromBankModel { ViewModels.shared.importFromBank(store: $0) }
                self.model = model
                await model.observe()
            }
            .task(id: model == nil) {
                guard let model else { return }
                for await effect in model.effects {
                    switch onEnum(of: effect) {
                    case .imported(let imported): toast = importedText(count: imported.count)
                    }
                }
            }
    }
}

private extension ImportFromBankUiState {
    static let loading = ImportFromBankUiState(isLoading: true, budgetCurrencyCode: "", items: [], needsConversion: false)
}

struct ImportFromBankScreen: View {
    let state: ImportFromBankUiState
    let send: (any ImportFromBankIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Card payments"))
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your card payments")
        } else if state.hasNothingToImport {
            ContentUnavailableView(
                "Nothing to move",
                systemImage: "chart.pie",
                description: Text("Card payments of the last 30 days that aren’t in the budget yet appear here.")
            )
        } else {
            List {
                Section {
                    ForEach(state.items, id: \.paymentId) { item in
                        ImportRow(
                            title: item.merchant, subtitle: subtitle(of: item), amount: item.amount,
                            isSelected: item.isSelected, isImported: item.isImported,
                            note: item.isShareImported ? Text("Your share is already in the budget, from Split") : nil,
                            category: ColorDot(label: item.category)
                        ) { send(ImportFromBankIntentItemToggled(paymentId: item.paymentId)) }
                    }
                } header: {
                    Text("Last 30 days")
                } footer: {
                    if state.needsConversion {
                        Text("Payments in another currency are converted to \(state.budgetCurrencyCode) at today’s rate.")
                    }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .safeAreaInset(edge: .bottom) {
                if state.canImport {
                    ImportButton(count: state.selectedCount) { send(ImportFromBankIntentImportClicked.shared) }
                }
            }
        }
    }

    /// "Groceries · Card 4821 · Dec 20".
    private func subtitle(of item: ImportPaymentItem) -> String {
        // Kotlin gives no year, and the text shows none: a leap year has every day.
        let day = Date.local(year: 2024, month: item.month, day: item.day)
        return [
            item.category.displayName,
            String(localized: "Card \(item.cardLast4)"),
            day.formatted(.dateTime.day().month(.abbreviated)),
        ].joined(separator: " · ")
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let groceries = CategoryLabel(presetKey: "groceries", name: "Groceries", colorIndex: 0)
    NavigationStack {
        ImportFromBankScreen(
            state: ImportFromBankUiState(
                isLoading: false, budgetCurrencyCode: "UAH",
                items: [
                    ImportPaymentItem(
                        paymentId: "1", merchant: "Green Basket", amount: "₴ 845,20", cardLast4: "4821", day: 20,
                        month: 12, category: groceries, isImported: false, isSelected: true, isShareImported: false
                    ),
                ],
                needsConversion: true
            ),
            send: { _ in }
        )
    }
}
