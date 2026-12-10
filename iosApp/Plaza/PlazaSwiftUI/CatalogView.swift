import PlazaDesignSystem
import SwiftUI

/// Design system showcase — SwiftUI twin of Compose `CatalogScreen` (app/catalog).
/// Hard-coded strings on purpose: this is a developer screen, not product UI.
struct CatalogView: View {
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
            }
            .padding(PlazaSpacing.md)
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
