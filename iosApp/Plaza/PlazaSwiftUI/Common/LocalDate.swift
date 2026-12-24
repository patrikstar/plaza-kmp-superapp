import Foundation

extension Date {
    /// A day or a moment that Kotlin gives as numbers, to be formatted for the user. Kotlin counts in the ISO calendar,
    /// whatever calendar the phone shows. Without a time it is noon: far from any change of the clocks.
    static func local(year: Int32, month: Int32, day: Int32, hour: Int32 = 12, minute: Int32 = 0) -> Date {
        let components = DateComponents(
            year: Int(year), month: Int(month), day: Int(day), hour: Int(hour), minute: Int(minute)
        )
        return Calendar(identifier: .gregorian).date(from: components) ?? .distantPast
    }
}
