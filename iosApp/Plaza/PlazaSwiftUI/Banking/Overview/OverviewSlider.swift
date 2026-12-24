import PlazaDesignSystem
import Shared
import SwiftUI

/// My accounts and then my cards, one page each (ADR-041 Amendment 3) — twin of Compose `OverviewSlider`. Edge to edge, so
/// the next page peeks in and says "swipe me".
struct OverviewSlider: View {
    let slides: [any OverviewSlide]
    @Binding var frontKey: String?
    let onTap: (String) -> Void

    /// `nil` until the first layout.
    @State private var width: CGFloat?

    var body: some View {
        VStack(spacing: PlazaSpacing.sm) {
            pages
            PageMarks(slides: slides, current: frontKey ?? slides.first?.key)
        }
        .frame(maxWidth: .infinity)
        .onGeometryChange(for: CGFloat.self, of: \.size.width) { width = $0 }
    }

    private var pages: some View {
        let pageWidth = width.map { min($0 - 2 * PlazaSpacing.md - Self.peek, Self.maxPageWidth) }
        return ScrollView(.horizontal) {
            HStack(spacing: PlazaSpacing.sm) {
                ForEach(slides, id: \.key) { slide in
                    Button { onTap(slide.key) } label: { Slide(slide: slide) }
                        .buttonStyle(.plain)
                        .frame(width: pageWidth)
                }
            }
            .scrollTargetLayout()
        }
        .contentMargins(.leading, PlazaSpacing.md, for: .scrollContent)
        // All that is left goes after the page: also the last one can come to the front.
        .contentMargins(.trailing, trailingMargin(pageWidth: pageWidth), for: .scrollContent)
        .scrollTargetBehavior(.viewAligned)
        .scrollPosition(id: $frontKey)
        .scrollIndicators(.hidden)
    }

    private func trailingMargin(pageWidth: CGFloat?) -> CGFloat {
        guard let width, let pageWidth else { return PlazaSpacing.md }
        return max(PlazaSpacing.md, width - PlazaSpacing.md - pageWidth)
    }

    /// How much of the next page shows.
    private static let peek: CGFloat = 24
    /// On a wide screen a card stays the size of a card.
    private static let maxPageWidth: CGFloat = 360
}

private struct Slide: View {
    let slide: any OverviewSlide

    var body: some View {
        switch onEnum(of: slide) {
        case .account(let account):
            AccountSlide(account: account)
        case .card(let card):
            // Two accounts may have the same name, but never the same currency.
            BankCardView(face: card.face, accountName: "\(card.accountName) · \(card.currencyCode)")
        case .openAccount:
            AddSlide(title: Text("Open another account"), detail: Text("In a currency you don’t have yet"))
        case .issueCard:
            AddSlide(title: Text("Get a new card"), detail: Text("For any of your accounts, free of charge"))
        }
    }
}

/// A surface with money, not a card: they are told apart before reading.
private struct AccountSlide: View {
    let account: OverviewSlideAccount

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(verbatim: account.name)
                .plazaTextStyle(.rowTitle)
                .foregroundStyle(Color.plazaTextPrimary)
            Text(verbatim: account.currencyCode)
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
            Spacer(minLength: 0)
            AmountText(account.balance, direction: .neutral, accessibilityLabel: account.balance, size: .hero)
            Spacer(minLength: 0)
            Text(verbatim: account.iban)
                .plazaTextStyle(.label)
                .foregroundStyle(Color.plazaTextSecondary)
        }
        .lineLimit(1)
        .modifier(SlideSurface())
    }
}

private struct AddSlide: View {
    let title: Text
    let detail: Text

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TintTile(symbol: "+", tint: .indigo)
            Spacer(minLength: 0)
            title
                .plazaTextStyle(.rowTitle)
                .foregroundStyle(Color.plazaTextPrimary)
            detail
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
        }
        .modifier(SlideSurface())
    }
}

/// As large as a card, so nothing under the slider moves from page to page.
private struct SlideSurface: ViewModifier {
    func body(content: Content) -> some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .padding(PlazaSpacing.md)
            .bankCardSize()
            .background(Color.plazaSurfaceDefault, in: RoundedRectangle(cornerRadius: PlazaRadius.xl, style: .continuous))
            // The page keeps its size, so its text stops growing at some point.
            .dynamicTypeSize(...DynamicTypeSize.accessibility1)
            .contentShape(Rectangle())
            .accessibilityElement(children: .combine)
    }
}

/// Round for accounts, a small bar for cards, with a gap between the two groups. The pages speak for themselves.
private struct PageMarks: View {
    let slides: [any OverviewSlide]
    let current: String?

    var body: some View {
        let firstCard = slides.firstIndex { Self.isOfCards($0) }
        HStack(spacing: PlazaSpacing.xs) {
            ForEach(Array(slides.enumerated()), id: \.element.key) { index, slide in
                let isCard = Self.isOfCards(slide)
                let isCurrent = slide.key == current
                RoundedRectangle(cornerRadius: isCard ? 2 : 4)
                    .fill(isCurrent ? Color.plazaBrandPrimary : Color.plazaTextSecondary.opacity(0.5))
                    .frame(width: isCurrent ? 20 : (isCard ? 12 : 8), height: 8)
                    .padding(.leading, index == firstCard && index > 0 ? PlazaSpacing.xs : 0)
            }
        }
        .animation(.easeInOut(duration: PlazaMotion.fast), value: current)
        .accessibilityHidden(true)
    }

    private static func isOfCards(_ slide: any OverviewSlide) -> Bool {
        slide is OverviewSlideCard || slide is OverviewSlideIssueCard
    }
}
