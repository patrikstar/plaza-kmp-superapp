package io.github.patrikstar.plaza.designtokens.emit

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.model.TokenPath

/**
 * Emits the SwiftUI side:
 * - `Colors.xcassets` — one `.colorset` per token with a light (any) and a dark appearance.
 *   iOS switches between them automatically when the system theme changes (like `values-night` on Android).
 * - `PlazaColors.swift` — typed accessors, e.g. `Color.plazaTextPrimary`.
 *
 * Returns relative file paths -> file contents.
 */
object SwiftColorsEmitter {

    private const val CATALOG = "Colors.xcassets"

    fun emit(
        light: Map<TokenPath, SrgbColor>,
        dark: Map<TokenPath, SrgbColor>,
        descriptions: Map<TokenPath, String>,
    ): Map<String, String> {
        val paths = light.keys.sortedBy { it.toString() }
        val files = LinkedHashMap<String, String>()
        files["$CATALOG/Contents.json"] = CATALOG_CONTENTS
        paths.forEach { path ->
            files["$CATALOG/${path.memberName()}.colorset/Contents.json"] =
                colorset(light.getValue(path), dark.getValue(path))
        }
        files["PlazaColors.swift"] = swiftAccessors(paths, descriptions)
        return files
    }

    private fun swiftAccessors(paths: List<TokenPath>, descriptions: Map<TokenPath, String>): String = buildString {
        appendLine("// $GENERATED_HEADER")
        appendLine()
        appendLine("import SwiftUI")
        appendLine()
        appendLine("/// Semantic color tokens. Light/dark variants live in Colors.xcassets and switch automatically.")
        appendLine("public extension Color {")
        paths.forEachIndexed { index, path ->
            if (index > 0) appendLine()
            appendLine("    /// `$path`" + (descriptions[path]?.let { " — $it" } ?: ""))
            val name = path.memberName()
            appendLine("    static let plaza${name.replaceFirstChar(Char::uppercaseChar)} = Color(\"$name\", bundle: .module)")
        }
        appendLine("}")
    }

    private fun colorset(light: SrgbColor, dark: SrgbColor): String = """
        |{
        |  "colors" : [
        |    {
        |      "color" : ${component(light)},
        |      "idiom" : "universal"
        |    },
        |    {
        |      "appearances" : [
        |        {
        |          "appearance" : "luminosity",
        |          "value" : "dark"
        |        }
        |      ],
        |      "color" : ${component(dark)},
        |      "idiom" : "universal"
        |    }
        |  ],
        |  "info" : {
        |    "author" : "xcode",
        |    "version" : 1
        |  }
        |}
        |""".trimMargin()

    private fun component(color: SrgbColor): String = """
        |{
        |        "color-space" : "srgb",
        |        "components" : {
        |          "alpha" : "${"%.3f".format(java.util.Locale.ROOT, color.alpha)}",
        |          "blue" : "0x%02X",
        |          "green" : "0x%02X",
        |          "red" : "0x%02X"
        |        }
        |      }""".trimMargin().format(color.blue8, color.green8, color.red8)

    private val CATALOG_CONTENTS = """
        |{
        |  "info" : {
        |    "author" : "xcode",
        |    "version" : 1
        |  }
        |}
        |""".trimMargin()
}
