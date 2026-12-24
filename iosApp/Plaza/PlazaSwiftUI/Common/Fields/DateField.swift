import PlazaDesignSystem
import SwiftUI

/// A date far from today, such as a date of birth: a form row with the date, and a wheel that opens under it, as in Apple's Contacts. Dates are days since
/// 1970-01-01, as in the shared code.
struct DateField: View {
    let title: LocalizedStringKey
    let epochDay: Int64?
    var range: DateFieldRange = .past
    let onSelect: (Int64) -> Void

    @State private var isPicking = false

    var body: some View {
        Button(action: togglePicker) {
            LabeledContent {
                if let epochDay {
                    Text(Date(epochDay: epochDay), format: .birthDate)
                        .foregroundStyle(isPicking ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                } else {
                    Text("Select")
                }
            } label: {
                Text(title).foregroundStyle(Color.plazaTextPrimary)
            }
        }
        if isPicking {
            DatePicker(
                title,
                selection: Binding(
                    get: { Date(epochDay: epochDay ?? range.firstShown) },
                    set: { onSelect($0.epochDay) }
                ),
                in: range.dates,
                displayedComponents: .date
            )
            .datePickerStyle(.wheel)
            .labelsHidden()
            .frame(maxWidth: .infinity)
            // A day must not depend on where the phone is.
            .environment(\.timeZone, .gmt)
        }
    }

    private func togglePicker() {
        // The wheel can't show "no date", so opening it chooses the one it starts with, visible in the row above.
        if !isPicking, epochDay == nil { onSelect(range.firstShown) }
        // The wheel would open under the keyboard of the field before it.
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        withAnimation { isPicking.toggle() }
    }
}

/// What the wheel lets choose, and where it starts.
enum DateFieldRange {
    /// Up to today, for a date of birth.
    case past
    /// From today on, for a document that is still valid.
    case future

    var dates: ClosedRange<Date> {
        switch self {
        case .past: Date.distantPast...Date.now
        case .future: Date.now...Date.distantFuture
        }
    }

    var firstShown: Int64 {
        switch self {
        // January 1, 1995: a few turns of the wheel from most adults.
        case .past: 9131
        // Documents are given for ten years: half of that is the shortest way to most dates.
        case .future: Date.now.epochDay + 5 * 365
        }
    }
}

extension Date {
    init(epochDay: Int64) {
        self.init(timeIntervalSince1970: TimeInterval(epochDay) * Self.secondsPerDay)
    }

    var epochDay: Int64 {
        Int64((timeIntervalSince1970 / Self.secondsPerDay).rounded(.down))
    }

    private static let secondsPerDay: TimeInterval = 86400
}

extension FormatStyle where Self == Date.FormatStyle {
    /// "December 19, 1990", in the order of the user's language.
    static var birthDate: Date.FormatStyle {
        Date.FormatStyle(timeZone: .gmt).day().month(.wide).year()
    }
}
