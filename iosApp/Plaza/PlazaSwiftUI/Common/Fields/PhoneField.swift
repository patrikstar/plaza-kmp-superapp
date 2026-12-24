import PlazaDesignSystem
import Shared
import SwiftUI

/// A phone number that gets its spaces while it is typed, by the rules of the shared kernel (ADR-044).
/// `text` has the spaces; Kotlin takes the number with or without them.
struct PhoneField: View {
    let title: LocalizedStringKey
    @Binding var text: String

    /// The number as it was when it got its spaces.
    @State private var spacedNumber = ""

    var body: some View {
        TextField(title, text: $text)
            .keyboardType(.phonePad)
            .textContentType(.telephoneNumber)
            // In a pause between two digits: a text that is replaced while the next digit arrives would lose it.
            .task(id: text) {
                guard (try? await Task.sleep(for: .milliseconds(50))) != nil else { return }
                addSpaces()
            }
    }

    private func addSpaces() {
        let number = text.dialed
        let isTypedAtTheEnd = number.hasPrefix(spacedNumber) || spacedNumber.hasPrefix(number)
        spacedNumber = number
        // Changing the text moves the cursor to its end. So while someone corrects the middle of the number, it stays as typed.
        guard isTypedAtTheEnd else { return }
        let formatted = Kernel.shared.formatPhone(input: number)
        if formatted != text { text = formatted }
    }
}

extension String {
    /// Without the separators: what the shared code calls a phone number, "+380501234567".
    var dialed: String {
        filter { $0 == "+" || ("0" ... "9").contains($0) }
    }
}
