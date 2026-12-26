import Foundation
import Shared

/// Words shared by the subscriptions' screens — twin of Compose `SubscriptionTexts.kt`.

extension SubscriptionCategoryUi {
    var text: String {
        switch self {
        case .groceries: String(localized: "Groceries")
        case .dining: String(localized: "Dining out")
        case .transport: String(localized: "Transport")
        case .housing: String(localized: "Housing")
        case .health: String(localized: "Health")
        case .entertainment: String(localized: "Entertainment")
        case .shopping: String(localized: "Shopping")
        case .other: String(localized: "Other")
        }
    }
}

extension BillingPeriodUi {
    /// After an amount: "per month".
    var text: String {
        switch self {
        case .week: String(localized: "per week")
        case .month: String(localized: "per month")
        case .quarter: String(localized: "per 3 months")
        case .year: String(localized: "per year")
        }
    }

    /// On its own: "Month".
    var choiceText: String {
        switch self {
        case .week: String(localized: "Week")
        case .month: String(localized: "Month")
        case .quarter: String(localized: "3 months")
        case .year: String(localized: "Year")
        }
    }
}

extension PaymentDayUi {
    /// "Today", "Tomorrow", "December 30" or "February 4, 2027".
    var text: String {
        switch daysLeft {
        case 0: return String(localized: "Today")
        case 1: return String(localized: "Tomorrow")
        default:
            let date = Date.local(year: year, month: month, day: day)
            return isThisYear
                ? date.formatted(.dateTime.day().month(.wide))
                : date.formatted(date: .long, time: .omitted)
        }
    }
}

extension ProblemUi {
    var text: String {
        let reason = switch reason {
        case .notEnoughMoney: String(localized: "Not paid: not enough money")
        case .cardFrozen: String(localized: "Not paid: the card is frozen")
        case .cardGone: String(localized: "The card is gone, choose another one")
        case .other: String(localized: "Not paid")
        }
        return isRetried ? String(localized: "\(reason). Trying again") : reason
    }
}
