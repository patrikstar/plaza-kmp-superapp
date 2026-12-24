import SwiftUI

public extension View {
    /// The frame of every Plaza screen — SwiftUI twin of Compose `PlazaScreenScaffold`: a large navigation title that
    /// collapses into the bar on scroll, and the canvas color edge to edge. The back button is NavigationStack's own.
    ///
    /// `isCompact` keeps the title small in the bar: a screen about one thing, with its own headline in the content.
    /// Pass `Text("Groups")` for a localized title or `Text(verbatim: state.name)` for data.
    func plazaScreen(title: Text, isCompact: Bool = false) -> some View {
        navigationTitle(title)
            .navigationBarTitleDisplayMode(isCompact ? .inline : .large)
            .background(Color.plazaBgCanvas.ignoresSafeArea())
    }

    /// A grouped list on the canvas (HIG inset-grouped style instead of Material cards).
    func plazaListStyle() -> some View {
        listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
    }

    /// The background of rows inside a `.plazaListStyle()` list. Apply to each row or section.
    func plazaRowBackground() -> some View {
        listRowBackground(Color.plazaSurfaceDefault)
    }

    /// Shows this view as a loading skeleton: real layout with placeholder data, drawn redacted, not tappable,
    /// read by VoiceOver as one element ("Loading groups"). Compose builds the same with `LoadingPlaceholder`.
    func plazaLoading(accessibilityLabel: Text) -> some View {
        redacted(reason: .placeholder)
            .allowsHitTesting(false)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(accessibilityLabel)
    }
}
