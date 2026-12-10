package io.github.patrikstar.plaza.designtokens

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.emit.ComposeColorsEmitter
import io.github.patrikstar.plaza.designtokens.emit.SwiftColorsEmitter
import io.github.patrikstar.plaza.designtokens.json.Json
import io.github.patrikstar.plaza.designtokens.json.JsonParseException
import io.github.patrikstar.plaza.designtokens.model.DesignTokenException
import io.github.patrikstar.plaza.designtokens.model.RawToken
import io.github.patrikstar.plaza.designtokens.model.TokenPath
import io.github.patrikstar.plaza.designtokens.model.TokenTree
import io.github.patrikstar.plaza.designtokens.resolve.ColorResolver
import io.github.patrikstar.plaza.designtokens.validate.ContrastCheck
import io.github.patrikstar.plaza.designtokens.validate.ContrastResult
import io.github.patrikstar.plaza.designtokens.validate.ThemeParity
import java.io.File

/** Generated files, keyed by path relative to their output root. */
data class GeneratedTokens(
    val kotlinFiles: Map<String, String>,
    val swiftFiles: Map<String, String>,
    val contrastReport: List<ContrastResult>,
)

/**
 * Pipeline: read JSON -> flatten -> resolve aliases per theme -> validate -> emit Kotlin and Swift.
 * Pure function of the input files: no Gradle APIs, fully unit-testable.
 *
 * Expected files in [tokensDir]: `palette.json`, `semantic.light.json`, `semantic.dark.json`, `contrast.json`.
 */
object DesignTokensGenerator {

    const val KOTLIN_PACKAGE = "io.github.patrikstar.plaza.core.designsystem.tokens"
    private val THEMES = listOf("light", "dark")

    fun generate(tokensDir: File): GeneratedTokens {
        fun read(name: String): Pair<String, String> {
            val file = File(tokensDir, name)
            if (!file.isFile) throw DesignTokenException("Missing token file: ${file.path}")
            return name to file.readText()
        }
        return generate(
            palette = read("palette.json"),
            themes = THEMES.associateWith { read("semantic.$it.json") },
            contrast = read("contrast.json"),
        )
    }

    /** Same as above, from (fileName, content) pairs — used by tests. */
    fun generate(
        palette: Pair<String, String>,
        themes: Map<String, Pair<String, String>>,
        contrast: Pair<String, String>,
    ): GeneratedTokens {
        val errors = mutableListOf<String>()
        fun parse(file: Pair<String, String>) = try {
            Json.parse(file.second, file.first)
        } catch (e: JsonParseException) {
            throw DesignTokenException(e.message ?: "Invalid JSON in ${file.first}")
        }

        val paletteTokens = TokenTree.flatten(parse(palette), palette.first)
        val themeTokens: Map<String, List<RawToken>> = themes.mapValues { (_, file) -> TokenTree.flatten(parse(file), file.first) }

        val resolved: Map<String, Map<TokenPath, SrgbColor>> = themeTokens.mapValues { (theme, tokens) ->
            val resolver = ColorResolver(paletteTokens + tokens)
            resolver.resolveAll(prefix = "color").also { resolver.errors.forEach { errors += "[$theme] $it" } }
        }
        errors += ThemeParity.check(resolved)

        val rules = try {
            ContrastCheck.parseRules(parse(contrast), contrast.first)
        } catch (e: IllegalArgumentException) {
            errors += e.message ?: "Invalid contrast rules"
            emptyList()
        }
        val report = ContrastCheck.evaluate(resolved, rules, errors)
        report.filterNot { it.passes }.forEach {
            errors += "[${it.theme}] Contrast too low: ${it.rule.foreground} on ${it.rule.background} = " +
                "%.2f:1, required %.1f:1".format(java.util.Locale.ROOT, it.ratio, it.rule.minRatio)
        }

        if (errors.isNotEmpty()) {
            throw DesignTokenException(
                "Design tokens are invalid (${errors.size} problem(s)):\n" + errors.distinct().joinToString("\n") { "  - $it" },
            )
        }

        val descriptions: Map<TokenPath, String> = themeTokens.values.flatten()
            .filter { it.description != null }
            .associate { it.path to it.description!! }

        val kotlin = mapOf(
            KOTLIN_PACKAGE.replace('.', '/') + "/PlazaColors.kt" to
                ComposeColorsEmitter.emit(KOTLIN_PACKAGE, resolved, descriptions),
        )
        val swift = SwiftColorsEmitter.emit(
            light = resolved.getValue("light"),
            dark = resolved.getValue("dark"),
            descriptions = descriptions,
        )
        return GeneratedTokens(kotlin, swift, report)
    }
}
