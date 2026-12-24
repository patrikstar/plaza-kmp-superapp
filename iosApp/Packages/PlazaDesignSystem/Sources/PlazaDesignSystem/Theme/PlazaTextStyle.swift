import SwiftUI
import UIKit

/// Plaza text styles — the same set as `PlazaTheme.typography` in Compose.
public enum PlazaTextStyle: Sendable {
    case display, headline, title, rowTitle, body, label, caption, amountHero, amountRow

    var token: PlazaTextStyleToken {
        switch self {
        case .display: PlazaTypographyTokens.display
        case .headline: PlazaTypographyTokens.headline
        case .title: PlazaTypographyTokens.title
        case .rowTitle: PlazaTypographyTokens.rowTitle
        case .body: PlazaTypographyTokens.body
        case .label: PlazaTypographyTokens.label
        case .caption: PlazaTypographyTokens.caption
        case .amountHero: PlazaTypographyTokens.amountHero
        case .amountRow: PlazaTypographyTokens.amountRow
        }
    }
}

public extension View {
    /// Applies a Plaza text style: font, Dynamic Type scaling, tabular digits, line height.
    /// SwiftUI counterpart of `style = PlazaTheme.typography.body` in Compose.
    func plazaTextStyle(_ style: PlazaTextStyle) -> some View {
        modifier(PlazaTextStyleModifier(token: style.token))
    }
}

private struct PlazaTextStyleModifier: ViewModifier {
    let token: PlazaTextStyleToken

    func body(content: Content) -> some View {
        content
            .font(font)
            .tracking(token.letterSpacing)
            .lineSpacing(extraLineSpacing)
    }

    /// `relativeTo:` is what makes a custom font follow Dynamic Type: it scales like the given system style.
    /// (On Android the same comes for free from `sp` units.)
    private var font: Font {
        let font = Font.custom(token.fontName, size: token.size, relativeTo: token.relativeTo.textStyle)
        // OpenType tabular figures ("tnum") — equivalent of `fontFeatureSettings = "tnum"` in Compose.
        return token.tabularNumbers ? font.monospacedDigit() : font
    }

    /// SwiftUI has no "line height": lines are laid out by the font's own metrics.
    /// We add the difference between the token line height and the font's natural one as line spacing.
    /// Approximation: computed at the base size, not re-scaled for Dynamic Type.
    private var extraLineSpacing: CGFloat {
        guard let uiFont = UIFont(name: token.fontName, size: token.size) else { return 0 }
        return max(0, token.lineHeight - uiFont.lineHeight)
    }
}
