import SwiftUI

/// A list row: title (up to two lines), subtitle below it, an optional trailing view and disclosure chevron —
/// SwiftUI twin of Compose `PlazaListRow`. Meant for `List` with `.plazaListStyle()`; wrap it in a `Button` to
/// make it tappable (the chevron tells the user it opens something, per HIG).
public struct PlazaListRow<Trailing: View>: View {
    private let title: Text
    private let subtitle: Text
    private let showsDisclosure: Bool
    private let trailing: Trailing

    public init(
        title: Text,
        subtitle: Text,
        showsDisclosure: Bool = false,
        @ViewBuilder trailing: () -> Trailing
    ) {
        self.title = title
        self.subtitle = subtitle
        self.showsDisclosure = showsDisclosure
        self.trailing = trailing()
    }

    public var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                title
                    .plazaTextStyle(.title)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .lineLimit(2)
                subtitle
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            Spacer(minLength: PlazaSpacing.xs)
            trailing
            if showsDisclosure {
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.tertiary)
                    .accessibilityHidden(true)
            }
        }
        .padding(.vertical, PlazaSpacing.xxs)
    }
}

public extension PlazaListRow where Trailing == EmptyView {
    init(title: Text, subtitle: Text, showsDisclosure: Bool = false) {
        self.init(title: title, subtitle: subtitle, showsDisclosure: showsDisclosure) { EmptyView() }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    List {
        PlazaListRow(title: Text(verbatim: "Weekend in Lviv"), subtitle: Text(verbatim: "4 members"), showsDisclosure: true) {
            LabeledAmount(label: "You are owed", formattedAmount: "+₴ 230,00", direction: .positive)
        }
        .plazaRowBackground()
        PlazaListRow(title: Text(verbatim: "Hotel, 2 nights"), subtitle: Text(verbatim: "Paid by you")) {
            AmountText("₴ 1 600,00", direction: .neutral, accessibilityLabel: "₴ 1 600,00")
        }
        .plazaRowBackground()
    }
    .plazaListStyle()
    .background(Color.plazaBgCanvas)
}
