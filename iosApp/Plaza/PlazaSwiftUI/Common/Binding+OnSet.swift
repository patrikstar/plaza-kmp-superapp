import SwiftUI

extension Binding where Value: Equatable {
    /// Tells Kotlin about a text as it is typed. Not through `onChange`: that one runs once per frame and skips what
    /// doesn't fit in, so a fast last letter of a password never arrived.
    func onSet(_ report: @escaping (Value) -> Void) -> Binding {
        Binding(
            get: { wrappedValue },
            set: { new in
                // A field also sets its old text, when it gets the focus. Nobody has typed then, so nothing is wrong yet.
                let isChanged = new != wrappedValue
                wrappedValue = new
                if isChanged { report(new) }
            }
        )
    }
}
