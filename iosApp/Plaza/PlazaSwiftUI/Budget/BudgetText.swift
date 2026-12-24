import Foundation
import PlazaDesignSystem
import Shared
import SwiftUI

extension CategoryLabel {
    /// A preset's localized name; a custom category (or a preset from a newer app version) shows its stored name.
    var displayName: String {
        switch presetKey {
        case "groceries": String(localized: "Groceries")
        case "dining": String(localized: "Dining out")
        case "transport": String(localized: "Transport")
        case "housing": String(localized: "Housing")
        case "health": String(localized: "Health")
        case "entertainment": String(localized: "Entertainment")
        case "shopping": String(localized: "Shopping")
        case "other": String(localized: "Other")
        default: name
        }
    }

    var color: Color { .category(colorIndex) }
}

extension Color {
    /// The chart color of a category: `color.chart.series1..8` (ADR-026).
    static func category(_ colorIndex: Int32) -> Color {
        let series: [Color] = [
            .plazaChartSeries1, .plazaChartSeries2, .plazaChartSeries3, .plazaChartSeries4,
            .plazaChartSeries5, .plazaChartSeries6, .plazaChartSeries7, .plazaChartSeries8,
        ]
        return series[Int(colorIndex) % series.count]
    }
}

extension BudgetTitleError {
    func message(maxLength: Int32) -> String {
        switch self {
        case .required: String(localized: "Enter a name")
        case .tooLong: String(localized: "At most \(Int(maxLength)) characters")
        }
    }
}

/// Decorative: the category's name is always next to it.
struct ColorDot: View {
    let label: CategoryLabel

    var body: some View {
        Circle()
            .fill(label.color)
            .frame(width: 12, height: 12)
            .accessibilityHidden(true)
    }
}

/// Which category, as a menu in its row — twin of Compose `categoryChips`.
struct CategoryPicker: View {
    let title: LocalizedStringKey
    let categories: [CategoryOption]
    let selectedId: Int64?
    let onSelect: (Int64) -> Void

    var body: some View {
        Picker(title, selection: Binding(get: { selectedId }, set: { if let id = $0 { onSelect(id) } })) {
            // A selection without a row of its own would be an invalid picker.
            if selectedId == nil { Text(verbatim: "").tag(Int64?.none) }
            ForEach(categories, id: \.id) { category in
                Text(verbatim: category.label.displayName).tag(Int64?.some(category.id))
            }
        }
    }
}
