import PlazaDesignSystem
import SwiftUI

/// A date of birth: a form row with the date, and a wheel that opens under it, as in Apple's Contacts. Dates are days since
/// 1970-01-01, as in the shared code.
struct BirthDateField: View {
    let title: LocalizedStringKey
    let epochDay: Int64?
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
                    get: { Date(epochDay: epochDay ?? Self.firstShown) },
                    set: { onSelect($0.epochDay) }
                ),
                in: ...Date.now,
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
        if !isPicking, epochDay == nil { onSelect(Self.firstShown) }
        withAnimation { isPicking.toggle() }
    }

    /// January 1, 1995: a few turns of the wheel from most adults.
    private static let firstShown: Int64 = 9131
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
