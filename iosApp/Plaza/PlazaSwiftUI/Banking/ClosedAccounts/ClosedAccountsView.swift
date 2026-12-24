import PlazaDesignSystem
import Shared
import SwiftUI

typealias ClosedAccountsModel = KotlinScreenModel<ClosedAccountsUiState, any ClosedAccountsIntent, any ClosedAccountsEffect>

/// The way to the history of closed accounts (ADR-046) — the twin of Compose `ClosedAccountsRoute`.
struct ClosedAccountsView: View {
    @State private var model: ClosedAccountsModel?

    var body: some View {
        ClosedAccountsScreen(
            state: model?.state ?? ClosedAccountsUiState(isLoading: true, accounts: []),
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? ClosedAccountsModel { ViewModels.shared.closedAccounts(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct ClosedAccountsScreen: View {
    let state: ClosedAccountsUiState
    let send: (any ClosedAccountsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Closed accounts"))
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading your accounts")
        } else if state.accounts.isEmpty {
            ContentUnavailableView(
                "No closed accounts",
                systemImage: "building.columns",
                description: Text("The history of accounts you close appears here.")
            )
        } else {
            List {
                ForEach(state.accounts, id: \.id) { account in
                    Button { send(ClosedAccountsIntentAccountClicked(id: account.id)) } label: {
                        PlazaListRow(
                            title: Text(verbatim: account.name),
                            subtitle: Text(verbatim: "\(account.iban) · \(closedText(account.closedOn))"),
                            showsDisclosure: true
                        ) {
                            Text(verbatim: account.currencyCode)
                                .plazaTextStyle(.label)
                                .foregroundStyle(Color.plazaTextSecondary)
                        }
                    }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
        }
    }
}

/// "Closed · December 23, 2026".
func closedText(_ day: HistoryItemDayHeader) -> String {
    String(localized: "Closed · \(day.text)")
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ClosedAccountsScreen(
            state: ClosedAccountsUiState(isLoading: false, accounts: [
                ClosedAccountUi(
                    id: "a", name: "Currency account", iban: "UA37 … 4567", currencyCode: "EUR",
                    closedOn: HistoryItemDayHeader(year: 2026, month: 12, day: 23, isToday: true, isYesterday: false)
                ),
            ]),
            send: { _ in }
        )
    }
}
