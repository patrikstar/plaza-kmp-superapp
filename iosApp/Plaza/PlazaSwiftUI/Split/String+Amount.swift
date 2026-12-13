import Foundation

extension String {
    /// "+₴ 230,00" / "−₴ 1 450,00" -> "₴ 230,00": VoiceOver reads "+"/"−" literally; the words carry the direction.
    var withoutSign: String {
        guard let first, first == "+" || first == "\u{2212}" else { return self }
        return String(dropFirst())
    }
}
