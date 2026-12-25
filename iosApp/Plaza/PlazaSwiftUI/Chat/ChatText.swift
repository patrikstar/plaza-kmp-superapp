import Foundation
import PlazaDesignSystem
import Shared
import SwiftUI

extension ChatDay {
    /// "Today", "Yesterday", or "December 18, 2026" in the user's language.
    var text: String {
        relativeText ?? date.formatted(date: .long, time: .omitted)
    }

    /// When a chat was last written in, as short as it can be: "14:05", "Yesterday", "December 18".
    func shortText(hour: Int32, minute: Int32) -> String {
        isToday ? clockTime(hour: hour, minute: minute) : relativeText ?? date.formatted(.dateTime.day().month(.wide))
    }

    private var relativeText: String? {
        if isToday { return String(localized: "Today") }
        return isYesterday ? String(localized: "Yesterday") : nil
    }

    private var date: Date { Date.local(year: year, month: month, day: day) }
}

/// "14:05" or "2:05 PM", as the phone is set.
func clockTime(hour: Int32, minute: Int32) -> String {
    Date.local(year: 2000, month: 1, day: 1, hour: hour, minute: minute).formatted(date: .omitted, time: .shortened)
}

/// "typing…", in a group with the names; `nil` when nobody is.
func typingText(names: [String], isGroup: Bool) -> String? {
    guard let first = names.first else { return nil }
    if !isGroup { return String(localized: "typing…") }
    return names.count == 1
        ? String(localized: "\(first) is typing…")
        : String(localized: "\(names.formatted(.list(type: .and))) are typing…")
}

extension MessageStatusUi {
    var text: String {
        switch self {
        case .sending: String(localized: "Sending")
        case .sent: String(localized: "Sent")
        case .read: String(localized: "Read")
        case .failed: String(localized: "Not sent")
        }
    }
}

/// A clock, one tick, two ticks, an exclamation mark: four shapes, so the color says nothing alone (ADR-010).
struct MessageStatusIcon: View {
    let status: MessageStatusUi

    var body: some View {
        Group {
            switch status {
            case .sending: Image(systemName: "clock")
            case .sent: Image(systemName: "checkmark")
            case .read:
                // The system has no symbol with two ticks.
                HStack(spacing: -5) {
                    Image(systemName: "checkmark")
                    Image(systemName: "checkmark")
                }
            case .failed: Image(systemName: "exclamationmark.circle")
            }
        }
        .font(.caption2.weight(.semibold))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: status.text))
    }
}

extension MoneyUi {
    /// "Transfer: ₴ 350,00", where a message is shown in one line.
    var summary: String {
        switch onEnum(of: self) {
        case .known(let money): "\(money.kindText): \(money.amount)"
        case .unknown: String(localized: "Money")
        }
    }

    /// `nil` until the transfer itself is here.
    var statusText: String? { (self as? MoneyUiKnown)?.knownStatusText }
}

extension MoneyUiKnown {
    var kindText: String {
        switch kind {
        case .transfer: String(localized: "Transfer")
        case .request: String(localized: "Request for money")
        }
    }

    fileprivate var knownStatusText: String {
        switch status {
        case .open: String(localized: "Not paid yet")
        case .completed: kind == .request ? String(localized: "Paid") : String(localized: "Arrived")
        case .declined: String(localized: "Declined")
        case .cancelled: String(localized: "Taken back")
        }
    }
}

enum ChatText {
    static var you: String { String(localized: "You") }
    static var deletedMessage: String { String(localized: "Message deleted") }
}
