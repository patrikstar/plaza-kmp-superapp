import SwiftUI

/// Rows on one surface with lines between them: what a section of an inset-grouped `List` looks like, for a screen that
/// scrolls something else too. Twin of Compose `PlazaRowGroup`.
public struct PlazaRowGroup<Item, ID: Hashable, Row: View>: View {
    private let items: [Item]
    private let id: KeyPath<Item, ID>
    private let row: (Item) -> Row

    public init(_ items: [Item], id: KeyPath<Item, ID>, @ViewBuilder row: @escaping (Item) -> Row) {
        self.items = items
        self.id = id
        self.row = row
    }

    public var body: some View {
        VStack(spacing: 0) {
            ForEach(items, id: id) { item in
                if item[keyPath: id] != items.first?[keyPath: id] { Divider() }
                row(item)
                    .padding(.vertical, PlazaSpacing.xs)
            }
        }
        .padding(.horizontal, PlazaSpacing.md)
        .background(Color.plazaSurfaceDefault, in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
    }
}
