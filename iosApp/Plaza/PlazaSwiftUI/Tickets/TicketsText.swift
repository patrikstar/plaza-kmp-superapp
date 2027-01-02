import Foundation
import Shared

/// Words shared by the screens of tickets — twin of Compose `TicketTexts.kt`.
extension CityUi {
    /// In the app's language, which isn't always the phone's.
    var text: String { localText(localNames, english: name) }
}

private func localText(_ byLanguage: [String: String], english: String) -> String {
    byLanguage[Bundle.main.preferredLocalizations.first ?? "en"] ?? english
}

func routeText(from: CityUi, to: CityUi) -> String { "\(from.text) – \(to.text)" }

extension EventUi {
    /// What the event is called in a list.
    var text: String {
        if let train { return routeText(from: train.from, to: train.to) }
        if let film { return localText(film.localTitles, english: title) }
        return title
    }
}

extension WallTimeUi {
    var timeText: String { clockTime(hour: hour, minute: minute) }

    /// "06:45, January 3".
    var timeAndDayText: String { "\(timeText), \(date.shortText)" }
}

/// "5 h 55 min".
func durationText(minutes: Int32) -> String {
    let (hours, rest) = Int(minutes).quotientAndRemainder(dividingBy: 60)
    if hours == 0 { return String(localized: "\(rest) min") }
    if rest == 0 { return String(localized: "\(hours) h") }
    return String(localized: "\(hours) h \(rest) min")
}

/// "9:41".
func countdownText(seconds: Int32) -> String {
    String(format: "%d:%02d", seconds / 60, seconds % 60)
}

extension SeatClassUi {
    var text: String {
        switch self {
        case .first: String(localized: "First class")
        case .second: String(localized: "Second class")
        case .lowerBerth: String(localized: "Lower berth")
        case .upperBerth: String(localized: "Upper berth")
        case .standard: String(localized: "Standard")
        case .comfort: String(localized: "Comfort")
        case .other: String(localized: "Seat")
        }
    }
}

/// "Car 2, seat 13", or "Row 5, seat 12" in a hall.
func seatText(section: String, row: String?, number: String) -> String {
    guard let row else { return String(localized: "Car \(section), seat \(number)") }
    return String(localized: "Row \(row), seat \(number)")
}

func seatsLeftText(_ free: Int32) -> String { String(localized: "\(Int(free)) seats left") }
