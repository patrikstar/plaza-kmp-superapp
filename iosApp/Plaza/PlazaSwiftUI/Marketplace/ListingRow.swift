import PlazaDesignSystem
import Shared
import SwiftUI

/// A listing as a row: the photo, the title, the status, the price and the city.
struct ListingRow: View {
    let item: ListingItem

    var body: some View {
        PlazaListRow(
            title: Text(verbatim: item.title),
            subtitle: Text(verbatim: [item.status.text, item.price, item.city].compactMap(\.self).joined(separator: " · ")),
            showsDisclosure: true
        ) {
            RowPhoto(url: item.coverUrl)
        } trailing: {
            EmptyView()
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint(Text("Open the listing"))
    }
}

struct RowPhoto: View {
    /// `nil` when the photo is gone.
    let url: String?

    var body: some View {
        PlazaPhoto(url: url ?? "")
            .frame(width: 56, height: 56)
            .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.sm, style: .continuous))
    }
}

extension ListingItem {
    static let previews = [
        ListingItem(
            id: "1", title: "City bike with a basket", price: "₴ 6 500,00", condition: .used, city: "Lviv", coverUrl: "",
            status: .active
        ),
        ListingItem(
            id: "2", title: "Desk lamp", price: "₴ 450,00", condition: .theNew, city: "Kyiv", coverUrl: "",
            status: .reserved
        ),
        ListingItem(
            id: "3", title: "Winter jacket, size M, worn twice", price: "€ 60,00", condition: .used,
            city: "Ivano-Frankivsk", coverUrl: "", status: .active
        ),
    ]
}
