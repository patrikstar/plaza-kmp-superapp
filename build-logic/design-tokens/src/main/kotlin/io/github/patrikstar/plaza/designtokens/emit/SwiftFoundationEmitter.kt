package io.github.patrikstar.plaza.designtokens.emit

import io.github.patrikstar.plaza.designtokens.model.FoundationTokens

/**
 * Emits SwiftUI code for theme-independent tokens.
 *
 * Swift 6 strict concurrency: every `static let` must be `Sendable`, so tokens are plain value types
 * (no `Font`/`Animation` stored in statics — those are created on demand by hand-written helpers).
 */
object SwiftFoundationEmitter {

    fun emit(tokens: FoundationTokens): Map<String, String> = mapOf(
        "PlazaTypography.swift" to typography(tokens),
        "PlazaDimens.swift" to dimens(tokens),
        "PlazaMotion.swift" to motion(tokens),
    )

    private fun StringBuilder.header(import: String) {
        appendLine("// $GENERATED_HEADER")
        appendLine()
        appendLine("import $import")
        appendLine()
    }

    private fun typography(tokens: FoundationTokens) = buildString {
        header("SwiftUI")
        appendLine("/// The Dynamic Type style a Plaza text style scales with (custom fonts don't scale on their own).")
        appendLine("public enum PlazaTextStyleRelation: String, Sendable {")
        appendLine("    case ${IOS_STYLES.joinToString(", ")}")
        appendLine()
        appendLine("    public var textStyle: Font.TextStyle {")
        appendLine("        switch self {")
        IOS_STYLES.forEach { appendLine("        case .$it: .$it") }
        appendLine("        }")
        appendLine("    }")
        appendLine("}")
        appendLine()
        appendLine("public struct PlazaTextStyleToken: Sendable {")
        appendLine("    /// PostScript name of the bundled font face, e.g. `Geist-Medium`.")
        appendLine("    public let fontName: String")
        appendLine("    public let size: CGFloat")
        appendLine("    public let lineHeight: CGFloat")
        appendLine("    public let letterSpacing: CGFloat")
        appendLine("    public let relativeTo: PlazaTextStyleRelation")
        appendLine("    /// Fixed-width digits (`.monospacedDigit()`) so amounts line up in columns.")
        appendLine("    public let tabularNumbers: Bool")
        appendLine("}")
        appendLine()
        appendLine("public enum PlazaTypographyTokens {")
        tokens.typography.forEachIndexed { index, s ->
            if (index > 0) appendLine()
            appendLine("    /// ${docLine(s.path, s.description)}")
            appendLine(
                "    public static let ${s.path.memberName()} = PlazaTextStyleToken(" +
                    "fontName: \"${s.face.postScriptName}\", size: ${s.fontSizePx.compact()}, " +
                    "lineHeight: ${s.lineHeightPx.compact()}, letterSpacing: ${s.letterSpacingPx.compact()}, " +
                    "relativeTo: .${s.iosTextStyle}, tabularNumbers: ${s.tabularNumbers})",
            )
        }
        appendLine("}")
        appendLine()
        appendLine("/// Font files bundled in this package; they must be registered once at app start.")
        appendLine("public enum PlazaFontFiles {")
        appendLine("    public static let all: [String] = [${tokens.fontFaces.joinToString { "\"${it.file}\"" }}]")
        appendLine("}")
    }

    private fun dimens(tokens: FoundationTokens) = buildString {
        header("CoreGraphics")
        tokens.dimensions.groupBy { it.path.segments.first() }.entries.forEachIndexed { index, (group, list) ->
            if (index > 0) appendLine()
            appendLine("public enum ${groupTypeName(group)} {")
            list.forEach { token ->
                appendLine("    /// ${docLine(token.path, token.description)}")
                appendLine("    public static let ${token.path.memberName()}: CGFloat = ${token.px.compact()}")
            }
            appendLine("}")
        }
    }

    private fun motion(tokens: FoundationTokens) = buildString {
        header("SwiftUI")
        appendLine("/// Cubic-bezier control points, the same values as on Android.")
        appendLine("public struct PlazaEasing: Sendable {")
        appendLine("    public let x1: Double, y1: Double, x2: Double, y2: Double")
        appendLine("}")
        appendLine()
        appendLine("public enum PlazaMotion {")
        tokens.durations.forEach { token ->
            appendLine("    /// ${docLine(token.path, token.description)}")
            appendLine("    public static let ${token.path.memberName()}: TimeInterval = ${(token.millis / 1000.0).toString()}")
        }
        tokens.easings.forEach { e ->
            appendLine()
            appendLine("    /// ${docLine(e.path, e.description)}")
            appendLine(
                "    public static let easing${e.path.memberName().replaceFirstChar(Char::uppercaseChar)} = " +
                    "PlazaEasing(x1: ${e.x1.compact()}, y1: ${e.y1.compact()}, x2: ${e.x2.compact()}, y2: ${e.y2.compact()})",
            )
        }
        appendLine("}")
        appendLine()
        appendLine("public extension Animation {")
        appendLine("    /// `.plaza(PlazaMotion.easingStandard, duration: PlazaMotion.base)`")
        appendLine("    static func plaza(_ easing: PlazaEasing, duration: TimeInterval) -> Animation {")
        appendLine("        .timingCurve(easing.x1, easing.y1, easing.x2, easing.y2, duration: duration)")
        appendLine("    }")
        appendLine("}")
    }

    private val IOS_STYLES = io.github.patrikstar.plaza.designtokens.parse.FoundationParser.IOS_TEXT_STYLES
}
