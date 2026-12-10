package io.github.patrikstar.plaza.designtokens

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.emit.ComposeColorsEmitter
import io.github.patrikstar.plaza.designtokens.emit.ComposeFoundationEmitter
import io.github.patrikstar.plaza.designtokens.emit.SwiftFoundationEmitter
import io.github.patrikstar.plaza.designtokens.emit.SwiftColorsEmitter
import io.github.patrikstar.plaza.designtokens.json.Json
import io.github.patrikstar.plaza.designtokens.json.JsonParseException
import io.github.patrikstar.plaza.designtokens.model.DesignTokenException
import io.github.patrikstar.plaza.designtokens.model.FontFace
import io.github.patrikstar.plaza.designtokens.model.RawToken
import io.github.patrikstar.plaza.designtokens.model.TokenPath
import io.github.patrikstar.plaza.designtokens.model.TokenTree
import io.github.patrikstar.plaza.designtokens.parse.FoundationParser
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
    /** Font files to bundle (copied by the Gradle task: binary files are not generated). */
    val fontFaces: List<FontFace> = emptyList(),
)

/**
 * Pipeline: read JSON -> flatten -> resolve aliases per theme -> validate -> emit Kotlin and Swift.
 * Pure function of the input files: no Gradle APIs, fully unit-testable.
 *
 * Expected files in [tokensDir]: `palette.json`, `semantic.light.json`, `semantic.dark.json`, `contrast.json`,
 * `typography.json`, `dimension.json`, `motion.json`.
 */
object DesignTokensGenerator {

    const val KOTLIN_PACKAGE = "io.github.patrikstar.plaza.core.designsystem.tokens"

    /** Must match `compose.resources.packageOfResClass` in core/designsystem/build.gradle.kts. */
    const val RESOURCES_PACKAGE = "io.github.patrikstar.plaza.core.designsystem.resources"
    private val THEMES = listOf("light", "dark")
    private val FOUNDATION_FILES = listOf("typography.json", "dimension.json", "motion.json")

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
            foundation = FOUNDATION_FILES.map(::read),
        )
    }

    /** Same as above, from (fileName, content) pairs — used by tests. */
    fun generate(
        palette: Pair<String, String>,
        themes: Map<String, Pair<String, String>>,
        contrast: Pair<String, String>,
        foundation: List<Pair<String, String>> = emptyList(),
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

        val foundationParser = FoundationParser(foundation.flatMap { TokenTree.flatten(parse(it), it.first) })
        val foundationTokens = foundationParser.parse()
        errors += foundationParser.errors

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
        ) + ComposeFoundationEmitter.emit(KOTLIN_PACKAGE, RESOURCES_PACKAGE, foundationTokens)
        val swift = SwiftColorsEmitter.emit(
            light = resolved.getValue("light"),
            dark = resolved.getValue("dark"),
            descriptions = descriptions,
        ) + SwiftFoundationEmitter.emit(foundationTokens)
        return GeneratedTokens(kotlin, swift, report, foundationTokens.fontFaces)
    }
}
