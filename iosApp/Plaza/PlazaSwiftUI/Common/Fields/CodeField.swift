import PlazaDesignSystem
import SwiftUI

/// A one-time code, one box for each digit — twin of Compose `PlazaCodeField`. The boxes only draw: one invisible text field
/// over them takes the input, so paste, the code from Mail or Messages above the keyboard and VoiceOver just work.
struct CodeField: View {
    let title: LocalizedStringKey
    @Binding var code: String
    let length: Int
    var isWrong = false

    @FocusState private var isFocused: Bool
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        HStack(spacing: PlazaSpacing.xs) {
            ForEach(0 ..< length, id: \.self) { index in
                box(at: index)
            }
        }
        .accessibilityHidden(true)
        .overlay {
            // Without a prompt it would write its title over the boxes.
            TextField(title, text: digits, prompt: Text(verbatim: ""))
                .accessibilityLabel(title)
                .keyboardType(.numberPad)
                .textContentType(.oneTimeCode)
                .focused($isFocused)
                .foregroundStyle(.clear)
                .tint(.clear)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .onAppear { isFocused = true }
        // Disabled while the code is checked, the field loses the keyboard; after a wrong one it's needed again.
        .onChange(of: isEnabled) { if isEnabled { isFocused = true } }
    }

    private var digits: Binding<String> {
        Binding(
            get: { code },
            set: { code = String($0.filter { ("0" ... "9").contains($0) }.prefix(length)) }
        )
    }

    private func box(at index: Int) -> some View {
        let digits = Array(code)
        let isNext = isFocused && index == min(digits.count, length - 1)
        let border: Color = isWrong ? .plazaAmountNegative : isNext ? .plazaBrandPrimary : .plazaBorderSubtle
        let shape = RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous)
        return Text(verbatim: index < digits.count ? String(digits[index]) : " ")
            .plazaTextStyle(.headline)
            .foregroundStyle(Color.plazaTextPrimary)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(Color.plazaSurfaceDefault, in: shape)
            .overlay { shape.strokeBorder(border, lineWidth: isNext || isWrong ? 2 : 1) }
    }
}
