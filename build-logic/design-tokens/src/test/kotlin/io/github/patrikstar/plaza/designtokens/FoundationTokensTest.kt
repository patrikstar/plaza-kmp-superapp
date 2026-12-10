package io.github.patrikstar.plaza.designtokens

import io.github.patrikstar.plaza.designtokens.json.Json
import io.github.patrikstar.plaza.designtokens.model.TokenTree
import io.github.patrikstar.plaza.designtokens.parse.FoundationParser
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoundationTokensTest {

    private val d = '$'

    private fun typography(weight: Int = 600, iosStyle: String = "body", unit: String = "px") = """
        {
          "font": { "family": { "base": {
            "${d}type": "fontFamily", "${d}value": "Geist",
            "${d}extensions": { "io.github.patrikstar.plaza.fontFaces": [
              { "weight": 400, "postScriptName": "Geist-Regular", "file": "Geist-Regular.ttf" },
              { "weight": 600, "postScriptName": "Geist-SemiBold", "file": "Geist-SemiBold.ttf" }
            ] }
          } } },
          "typography": { "${d}type": "typography",
            "amount": { "hero": {
              "${d}value": {
                "fontFamily": "{font.family.base}",
                "fontSize": { "value": 40, "unit": "$unit" },
                "fontWeight": $weight,
                "lineHeight": 1.2
              },
              "${d}extensions": { "io.github.patrikstar.plaza.typography": { "iosTextStyle": "$iosStyle", "tabularNumbers": true } }
            } }
          }
        }
    """.trimIndent()

    private val motion = """
        {
          "duration": { "${d}type": "duration", "base": { "${d}value": { "value": 0.22, "unit": "s" } } },
          "easing": { "${d}type": "cubicBezier", "standard": { "${d}value": [0.2, 0, 0, 1] } },
          "spacing": { "${d}type": "dimension", "md": { "${d}value": { "value": 16, "unit": "px" } } }
        }
    """.trimIndent()

    private fun parse(vararg files: String): FoundationParser =
        FoundationParser(files.flatMap { TokenTree.flatten(Json.parse(it), "test.json") }).also { it.parse() }

    @Test
    fun `parses a typography token with alias, face and iOS text style`() {
        val parser = FoundationParser(TokenTree.flatten(Json.parse(typography()), "typography.json"))
        val tokens = parser.parse()

        assertTrue(parser.errors.isEmpty(), parser.errors.joinToString())
        val hero = tokens.typography.single()
        assertEquals("Geist-SemiBold", hero.face.postScriptName)
        assertEquals(48.0, hero.lineHeightPx, 1e-9)
        assertTrue(hero.tabularNumbers)
    }

    @Test
    fun `fails when no font face exists for a weight`() {
        assertContains(parse(typography(weight = 500)).errors.joinToString(), "no bundled 'Geist' font face for weight 500")
    }

    @Test
    fun `rejects rem units and unknown iOS text styles`() {
        assertContains(parse(typography(unit = "rem")).errors.joinToString(), "only 'px' is supported")
        assertContains(parse(typography(iosStyle = "giant")).errors.joinToString(), "iosTextStyle must be one of")
    }

    @Test
    fun `emits Compose and Swift code for typography, dimensions and motion`() {
        val parser = FoundationParser(
            TokenTree.flatten(Json.parse(typography()), "typography.json") + TokenTree.flatten(Json.parse(motion), "motion.json"),
        )
        val tokens = parser.parse()
        assertTrue(parser.errors.isEmpty(), parser.errors.joinToString())

        val kotlin = io.github.patrikstar.plaza.designtokens.emit.ComposeFoundationEmitter.emit("p", "p.res", tokens)
        assertContains(kotlin.getValue("p/PlazaTypographyTokens.kt"), "val amountHero: PlazaTextStyleToken = PlazaTextStyleToken(FontWeight(600), 40.sp, 48.sp, 0.sp, true)")
        assertContains(kotlin.getValue("p/PlazaDimens.kt"), "public val md: Dp = 16.dp")
        assertContains(kotlin.getValue("p/PlazaMotion.kt"), "public val baseMillis: Int = 220")
        assertContains(kotlin.getValue("p/PlazaMotion.kt"), "CubicBezierEasing(0.2f, 0f, 0f, 1f)")
        assertContains(kotlin.getValue("p/PlazaFonts.kt"), "import p.res.geist_semibold")
        assertContains(kotlin.getValue("p/PlazaFonts.kt"), "Font(Res.font.geist_semibold, FontWeight(600)),")

        val swift = io.github.patrikstar.plaza.designtokens.emit.SwiftFoundationEmitter.emit(tokens)
        assertContains(swift.getValue("PlazaTypography.swift"), "fontName: \"Geist-SemiBold\", size: 40, lineHeight: 48")
        assertContains(swift.getValue("PlazaTypography.swift"), "relativeTo: .body, tabularNumbers: true")
        assertContains(swift.getValue("PlazaDimens.swift"), "public static let md: CGFloat = 16")
        assertContains(swift.getValue("PlazaMotion.swift"), "public static let base: TimeInterval = 0.22")
    }
}
