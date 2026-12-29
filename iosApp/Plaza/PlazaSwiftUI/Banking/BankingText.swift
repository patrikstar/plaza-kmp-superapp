import Foundation
import Shared

/// Words shared by Banking's screens — twin of Compose `BankingText.kt`. Dates and times follow the phone's settings.

/// The network's name as printed on the card; a network from a newer app version shows its key.
func networkName(_ networkKey: String) -> String {
    switch networkKey {
    case "visa": "VISA"
    case "mastercard": "Mastercard"
    default: networkKey
    }
}

extension CardFace {
    /// What VoiceOver says for a card: never the full number, even while it is shown.
    var accessibilityText: String {
        // Masked or shown, the number ends with the last four digits.
        let last4 = String(number.suffix(4))
        let network = networkName(networkKey)
        let card = isFrozen
            ? String(localized: "\(network) card \(last4), frozen")
            : String(localized: "\(network) card \(last4)")
        return [name, card].compactMap(\.self).joined(separator: ", ")
    }
}

extension HistoryItemDayHeader {
    /// "Today", "Yesterday" or "December 18, 2026".
    var text: String {
        if isToday { return String(localized: "Today") }
        if isYesterday { return String(localized: "Yesterday") }
        return longText
    }

    /// "December 18, 2026", also for a day that is near.
    var longText: String { date().formatted(date: .long, time: .omitted) }

    /// "Yesterday, 18:29".
    func text(hour: Int32, minute: Int32) -> String {
        "\(text), \(date(hour: hour, minute: minute).formatted(date: .omitted, time: .shortened))"
    }

    fileprivate func date(hour: Int32 = 12, minute: Int32 = 0) -> Date {
        Date.local(year: year, month: month, day: day, hour: hour, minute: minute)
    }
}

extension LocalTimeUi {
    /// "December 18, 2026 at 14:05".
    var text: String {
        Date.local(year: year, month: month, day: day, hour: hour, minute: minute)
            .formatted(date: .long, time: .shortened)
    }
}

extension HistoryItemTransaction {
    /// "Card 4821 · 14:05", "Payment · Processing · 14:05", "Card 4821 · In Split · 14:05".
    func subtitle(on day: HistoryItemDayHeader) -> String {
        [kindText, isInSplit ? String(localized: "In Split") : openStatusText, time(on: day)].compactMap(\.self).joined(separator: " · ")
    }

    fileprivate func time(on day: HistoryItemDayHeader) -> String {
        day.date(hour: hour, minute: minute).formatted(date: .omitted, time: .shortened)
    }

    /// A completed payment reads like any other line; only one still on its way, or bounced, says so.
    fileprivate var openStatusText: String? {
        paymentStatus.flatMap { $0 == .completed ? nil : $0.text }
    }

    private var kindText: String {
        switch kind {
        case .cardPayment: String(localized: "Card \(cardLast4 ?? "")")
        case .income: String(localized: "Income")
        case .welcomeBonus: String(localized: "Welcome bonus")
        case .transferIn: String(localized: "Transfer from your account")
        case .transferOut: String(localized: "Transfer to your account")
        case .paymentOut: String(localized: "Payment")
        case .paymentIn: String(localized: "Received")
        case .refund: String(localized: "Refund")
        case .interest: String(localized: "Interest")
        case .loanPayout: String(localized: "Loan")
        case .loanPayment: String(localized: "Loan payment")
        }
    }
}

extension RecentTransaction {
    /// "Yesterday, 18:29", and first the status of a payment still on its way: a line outside its account's history.
    var subtitle: String {
        let moment = "\(day.text), \(transaction.time(on: day))"
        return [transaction.openStatusText, moment].compactMap(\.self).joined(separator: " · ")
    }
}

extension TransactionStatusUi {
    var text: String {
        switch self {
        case .pending: String(localized: "Processing")
        case .completed: String(localized: "Completed")
        case .rejected: String(localized: "Rejected")
        }
    }
}

extension PaymentStatusUi {
    var text: String {
        switch self {
        case .pending: String(localized: "Processing")
        case .held: String(localized: "Held")
        case .completed: String(localized: "Completed")
        case .rejectedAccountClosed: String(localized: "Rejected")
        case .returned: String(localized: "Returned")
        }
    }
}

extension PeriodUi {
    /// "Dec 1 – 5, 2026", or the one day it covers.
    var text: String {
        let first = Date(epochDay: from.epochDay)
        guard from != to else { return first.formatted(.birthDate) }
        let style = Date.IntervalFormatStyle(timeZone: .gmt).day().month(.abbreviated).year()
        return (first..<Date(epochDay: to.epochDay)).formatted(style)
    }
}

extension AmountRangeUi {
    /// "₴ 200,00 – ₴ 300,00", "From ₴ 200,00", "Up to ₴ 300,00".
    var text: String {
        switch (from, to) {
        case (let from?, let to?): "\(from) – \(to)"
        case (let from?, nil): String(localized: "From \(from)")
        default: String(localized: "Up to \(to ?? "")")
        }
    }
}
