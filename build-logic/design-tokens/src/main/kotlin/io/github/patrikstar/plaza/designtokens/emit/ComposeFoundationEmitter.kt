package io.github.patrikstar.plaza.designtokens.emit

import io.github.patrikstar.plaza.designtokens.model.FoundationTokens

/**
 * Emits Compose code for theme-independent tokens.
 * Typography is emitted as data (`PlazaTextStyleToken`): turning it into a `TextStyle` needs the bundled
 * font, which is loaded by hand-written theme code (resources differ per platform).
 */
object ComposeFoundationEmitter {

    fun emit(packageName: String, resourcesPackage: String, tokens: FoundationTokens): Map<String, String> {
        val dir = packageName.replace('.', '/')
        return mapOf(
            "$dir/PlazaTypographyTokens.kt" to typography(packageName, tokens),
            "$dir/PlazaDimens.kt" to dimens(packageName, tokens),
            "$dir/PlazaMotion.kt" to motion(packageName, tokens),
            "$dir/PlazaFonts.kt" to fonts(packageName, resourcesPackage, tokens),
        )
    }

    private fun fonts(packageName: String, resourcesPackage: String, tokens: FoundationTokens) = buildString {
        val names = tokens.fontFaces.map { composeResourceName(it.file) }
        header(
            packageName,
            "androidx.compose.runtime.Composable",
            "androidx.compose.ui.text.font.FontFamily",
            "androidx.compose.ui.text.font.FontWeight",
            "org.jetbrains.compose.resources.Font",
            "$resourcesPackage.Res",
            *names.map { "$resourcesPackage.$it" }.toTypedArray(),
        )
        appendLine("/** The brand font family with all bundled static faces. Composable: fonts load from Compose resources. */")
        appendLine("@Composable")
        appendLine("internal fun plazaFontFamily(): FontFamily = FontFamily(")
        tokens.fontFaces.forEach { face ->
            appendLine("    Font(Res.font.${composeResourceName(face.file)}, FontWeight(${face.weight})),")
        }
        appendLine(")")
    }

    private fun StringBuilder.header(packageName: String, vararg imports: String) {
        appendLine("// $GENERATED_HEADER")
        appendLine("package $packageName")
        appendLine()
        imports.sorted().forEach { appendLine("import $it") }
        appendLine()
    }

    private fun typography(packageName: String, tokens: FoundationTokens) = buildString {
        header(
            packageName,
            "androidx.compose.runtime.Immutable",
            "androidx.compose.ui.text.font.FontWeight",
            "androidx.compose.ui.unit.TextUnit",
            "androidx.compose.ui.unit.sp",
        )
        appendLine("/** One text style as plain data; PlazaTheme combines it with the bundled font into a `TextStyle`. */")
        appendLine("@Immutable")
        appendLine("public data class PlazaTextStyleToken(")
        appendLine("    public val fontWeight: FontWeight,")
        appendLine("    public val fontSize: TextUnit,")
        appendLine("    public val lineHeight: TextUnit,")
        appendLine("    public val letterSpacing: TextUnit,")
        appendLine("    /** Fixed-width digits (OpenType feature `tnum`) so amounts line up in columns. */")
        appendLine("    public val tabularNumbers: Boolean,")
        appendLine(")")
        appendLine()
        appendLine("internal object PlazaTypographyTokens {")
        tokens.typography.forEachIndexed { index, style ->
            if (index > 0) appendLine()
            appendLine("    /** ${docLine(style.path, style.description)} */")
            appendLine(
                "    val ${style.path.memberName()}: PlazaTextStyleToken = PlazaTextStyleToken(" +
                    "FontWeight(${style.face.weight}), ${style.fontSizePx.compact()}.sp, " +
                    "${style.lineHeightPx.compact()}.sp, ${style.letterSpacingPx.compact()}.sp, ${style.tabularNumbers})",
            )
        }
        appendLine("}")
    }

    private fun dimens(packageName: String, tokens: FoundationTokens) = buildString {
        header(packageName, "androidx.compose.ui.unit.Dp", "androidx.compose.ui.unit.dp")
        tokens.dimensions.groupBy { it.path.segments.first() }.entries.forEachIndexed { index, (group, list) ->
            if (index > 0) appendLine()
            appendLine("public object ${groupTypeName(group)} {")
            list.forEach { token ->
                appendLine("    /** ${docLine(token.path, token.description)} */")
                appendLine("    public val ${token.path.memberName()}: Dp = ${token.px.compact()}.dp")
            }
            appendLine("}")
        }
    }

    private fun motion(packageName: String, tokens: FoundationTokens) = buildString {
        header(packageName, "androidx.compose.animation.core.CubicBezierEasing", "androidx.compose.animation.core.Easing")
        appendLine("/** Use with `tween(durationMillis = PlazaMotion.durationBaseMillis, easing = PlazaMotion.easingStandard)`. */")
        appendLine("public object PlazaMotion {")
        tokens.durations.forEach { token ->
            appendLine("    /** ${docLine(token.path, token.description)} */")
            appendLine("    public val ${token.path.memberName()}Millis: Int = ${token.millis}")
        }
        tokens.easings.forEach { e ->
            appendLine()
            appendLine("    /** ${docLine(e.path, e.description)} */")
            appendLine(
                "    public val easing${e.path.memberName().replaceFirstChar(Char::uppercaseChar)}: Easing = " +
                    "CubicBezierEasing(${e.x1.floatLiteral()}, ${e.y1.floatLiteral()}, ${e.x2.floatLiteral()}, ${e.y2.floatLiteral()})",
            )
        }
        appendLine("}")
    }
}
