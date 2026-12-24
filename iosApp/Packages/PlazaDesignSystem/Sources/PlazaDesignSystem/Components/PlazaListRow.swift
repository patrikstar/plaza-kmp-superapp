import SwiftUI

/// A list row: an optional leading view (a `TintTile`, an avatar), title (up to two lines), subtitle below it, an
/// optional trailing view and disclosure chevron — SwiftUI twin of Compose `PlazaListRow`. Meant for `List` with
/// `.plazaListStyle()`; wrap it in a `Button` to make it tappable (the chevron tells the user it opens something, per HIG).
public struct PlazaListRow<Leading: View, Trailing: View>: View {
    private let title: Text
    private let subtitle: Text
    private let showsDisclosure: Bool
    private let leading: Leading
    private let trailing: Trailing

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    public init(
        title: Text,
        subtitle: Text,
        showsDisclosure: Bool = false,
        @ViewBuilder leading: () -> Leading,
        @ViewBuilder trailing: () -> Trailing
    ) {
        self.title = title
        self.subtitle = subtitle
        self.showsDisclosure = showsDisclosure
        self.leading = leading()
        self.trailing = trailing()
    }

    public var body: some View {
        // With a large system font the amount leaves no width for the title, so it moves under it (ADR-010: 200%).
        let isStacked = dynamicTypeSize.isAccessibilitySize
        HStack(spacing: PlazaSpacing.sm) {
            leading
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                title
                    .plazaTextStyle(.rowTitle)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .lineLimit(2)
                subtitle
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
                if isStacked { trailing }
            }
            // The line between rows starts at the title: by itself it starts at the first text, the letter of the tile.
            .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
            Spacer(minLength: PlazaSpacing.xs)
            if !isStacked { trailing }
            if showsDisclosure {
                DisclosureChevron()
            }
        }
        .padding(.vertical, PlazaSpacing.xxs)
        // The whole row reacts to a tap, not only its text.
        .contentShape(Rectangle())
    }
}

public extension PlazaListRow where Leading == EmptyView {
    init(title: Text, subtitle: Text, showsDisclosure: Bool = false, @ViewBuilder trailing: () -> Trailing) {
        self.init(title: title, subtitle: subtitle, showsDisclosure: showsDisclosure, leading: { EmptyView() }, trailing: trailing)
    }
}

public extension PlazaListRow where Leading == EmptyView, Trailing == EmptyView {
    init(title: Text, subtitle: Text, showsDisclosure: Bool = false) {
        self.init(title: title, subtitle: subtitle, showsDisclosure: showsDisclosure) { EmptyView() }
    }
}

/// The "opens something" arrow of a row that isn't a `NavigationLink`, which would draw its own.
public struct DisclosureChevron: View {
    public init() {}

    public var body: some View {
        Image(systemName: "chevron.right")
            .font(.footnote.weight(.semibold))
            .foregroundStyle(.tertiary)
            .accessibilityHidden(true)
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
