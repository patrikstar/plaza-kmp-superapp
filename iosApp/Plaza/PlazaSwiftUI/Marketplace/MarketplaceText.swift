import Foundation
import Shared

extension CategoryUi {
    var text: String {
        switch self {
        case .electronics: String(localized: "Electronics")
        // "Home" alone is the first tab.
        case .home: String(localized: "marketplace.category.home", defaultValue: "Home")
        case .clothes: String(localized: "Clothes")
        case .kids: String(localized: "For children")
        case .sport: String(localized: "Sport")
        case .transport: String(localized: "Transport")
        case .books: String(localized: "Books")
        case .other: String(localized: "Other")
        }
    }
}

extension ConditionUi {
    var text: String {
        switch self {
        case .theNew: String(localized: "New")
        case .used: String(localized: "Used")
        }
    }
}

extension ListingStatusUi {
    /// `nil` while it is for sale: that needs no words.
    var text: String? {
        switch self {
        case .active: nil
        case .reserved: String(localized: "Reserved")
        case .sold: String(localized: "Sold")
        }
    }
}

extension MarketplaceDayUi {
    /// "Today", "Yesterday" or "December 18, 2026".
    var text: String {
        if isToday { return String(localized: "Today") }
        if isYesterday { return String(localized: "Yesterday") }
        return longText
    }

    /// Inside a sentence.
    var longText: String {
        Date.local(year: year, month: month, day: day).formatted(date: .long, time: .omitted)
    }
}
