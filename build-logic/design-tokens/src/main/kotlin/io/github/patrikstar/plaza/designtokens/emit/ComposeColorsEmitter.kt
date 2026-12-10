package io.github.patrikstar.plaza.designtokens.emit

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.model.TokenPath

/**
 * Emits a Compose `PlazaColors` class plus one instance per theme.
 *
 * String templates instead of KotlinPoet: the output is a flat list of properties,
 * so a code-generation library would add a dependency without adding safety.
 */
object ComposeColorsEmitter {

    fun emit(
        packageName: String,
        themes: Map<String, Map<TokenPath, SrgbColor>>,
        descriptions: Map<TokenPath, String>,
    ): String {
        val paths = themes.values.first().keys.sortedBy { it.toString() }
        return buildString {
            appendLine("// $GENERATED_HEADER")
            appendLine("package $packageName")
            appendLine()
            appendLine("import androidx.compose.runtime.Immutable")
            appendLine("import androidx.compose.ui.graphics.Color")
            appendLine()
            appendLine("/** Semantic color tokens. Screens use these, never raw palette values. */")
            appendLine("@Immutable")
            appendLine("public data class PlazaColors(")
            paths.forEach { path ->
                descriptions[path]?.let { appendLine("    /** `$path` — $it */") } ?: appendLine("    /** `$path` */")
                appendLine("    public val ${path.memberName()}: Color,")
            }
            appendLine(")")
            themes.toSortedMap().forEach { (theme, colors) ->
                appendLine()
                appendLine("internal val ${theme.replaceFirstChar(Char::uppercaseChar)}PlazaColors: PlazaColors = PlazaColors(")
                paths.forEach { path ->
                    val color = colors.getValue(path)
                    appendLine("    ${path.memberName()} = Color(${color.argbHex}), // ${color.rgbHex}")
                }
                appendLine(")")
            }
        }
    }
}
