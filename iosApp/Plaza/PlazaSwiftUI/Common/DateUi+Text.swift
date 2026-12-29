import Foundation
import Shared

/// Twin of `PlazaStrings.longDate` and `shortDate`; the format follows the phone's settings.
extension DateUi {
    /// "December 31, 2026".
    var longText: String { date.formatted(date: .long, time: .omitted) }

    /// "December 31": for a day whose year is clear.
    var shortText: String { date.formatted(.dateTime.day().month(.wide)) }

    private var date: Date { .local(year: year, month: month, day: day) }
}
