import PlazaDesignSystem
import Shared
import SwiftUI

/// Design system showcase — SwiftUI twin of Compose `CatalogScreen` (app/catalog).
/// Hard-coded strings on purpose: this is a developer screen, not product UI.
struct CatalogView: View {
    @State private var showsLoading = false
    @State private var dialog: (any ScreenDialog)?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: PlazaSpacing.md) {
                Text("Plaza")
                    .plazaTextStyle(.display)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .accessibilityAddTraits(.isHeader)

                PlazaCard {
                    Text("Total balance")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                    AmountText(
                        "₴ 12 480,50",
                        direction: .neutral,
                        accessibilityLabel: "Total balance 12480 hryvnias 50 kopiyok",
                        size: .hero
                    )
                }

                PlazaCard {
                    Text("Weekend in Lviv")
                        .plazaTextStyle(.title)
                        .foregroundStyle(Color.plazaTextPrimary)
                        .accessibilityAddTraits(.isHeader)
                    ExpenseRow(title: "Olena owes you", amount: "+₴ 350,00", direction: .positive, a11y: "Olena owes you 350 hryvnias")
                    ExpenseRow(title: "You owe Taras", amount: "−₴ 120,00", direction: .negative, a11y: "You owe Taras 120 hryvnias")
                    ExpenseRow(title: "Dinner, split equally", amount: "₴ 1 111,11", direction: .neutral, a11y: "Dinner 1111 hryvnias 11 kopiyok")
                }

                Button("Add expense") {}
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                Button("Settle up") {}
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))

                PlazaCard {
                    PlazaListRow(title: Text("Weekend in Lviv"), subtitle: Text("4 members"), showsDisclosure: true) {
                        LabeledAmount(label: "You are owed", formattedAmount: "+₴ 230,00", direction: .positive)
                    }
                    PlazaListRow(title: Text("Flat on Khreshchatyk"), subtitle: Text("3 members")) {
                        LabeledAmount(label: "You owe", formattedAmount: "\u{2212}₴ 1 450,00", direction: .negative)
                    }
                    HStack(spacing: PlazaSpacing.sm) {
                        InitialAvatar(name: "Olena")
                        Text("Olena")
                            .plazaTextStyle(.body)
                            .foregroundStyle(Color.plazaTextPrimary)
                    }
                }

                QrCode(text: "https://plaza.example")

                PlazaCard {
                    PlazaListRow(title: Text("Placeholder group"), subtitle: Text("3 members"))
                }
                .plazaLoading(accessibilityLabel: Text("Loading"))

                Button("Show loading") { showsLoading = true }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                Button("Show error") { dialog = ScreenDialogGeneralError.shared }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                Button("Show no internet") { dialog = ScreenDialogNoInternet.shared }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                Button("Show load failed") {
                    dialog = ScreenDialogLoadFailed(code: "client.network.no_connection", canGoBack: true, attempt: 1)
                }
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                Button("Show not found") { dialog = ScreenDialogNotFound.shared }
                    .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))

                ToastView(text: "Expense added")
            }
            .padding(PlazaSpacing.md)
        }
        .plazaOverlays(
            ScreenOverlays(loadingCount: showsLoading ? 1 : 0, dialogs: dialog.map { [$0] } ?? []),
            onDismiss: { _ in dialog = nil },
            // Blocking dialogs: any action just closes them here (a ViewModel would retry or leave the screen).
            onAction: { _, _ in dialog = nil }
        )
        .task(id: showsLoading) {
            guard showsLoading else { return }
            try? await Task.sleep(for: .seconds(1.5))
            showsLoading = false
        }
        // Content respects the safe area (like Compose `safeDrawingPadding()`),
        // while the background is drawn edge-to-edge behind the status bar and home indicator.
        .background(Color.plazaBgCanvas.ignoresSafeArea())
    }
}

private struct ExpenseRow: View {
    let title: String
    let amount: String
    let direction: AmountDirection
    let a11y: String

    var body: some View {
        HStack {
            Text(title)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
            Spacer(minLength: PlazaSpacing.xs)
            AmountText(amount, direction: direction, accessibilityLabel: a11y)
        }
        // One VoiceOver element per row; a11y already contains the title ("Olena owes you 350 hryvnias"),
        // so children are ignored instead of combined (combine would read the title twice).
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(a11y)
    }
}

#Preview("Light") {
    let _ = PlazaFonts.register()
    CatalogView()
}

#Preview("Dark") {
    let _ = PlazaFonts.register()
    CatalogView().preferredColorScheme(.dark)
}
