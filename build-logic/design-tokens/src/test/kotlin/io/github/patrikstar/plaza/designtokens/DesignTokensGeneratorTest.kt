package io.github.patrikstar.plaza.designtokens

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.model.DesignTokenException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesignTokensGeneratorTest {

    private fun color(hex: String): String {
        val c = listOf(1, 3, 5).map { hex.substring(it, it + 2).toInt(16) / 255.0 }
        return """{ "colorSpace": "srgb", "components": [${c.joinToString()}], "alpha": 1 }"""
    }

    private val palette = "palette.json" to """
        {
          "palette": {
            "${'$'}type": "color",
            "white": { "${'$'}value": ${color("#FFFFFF")} },
            "black": { "${'$'}value": ${color("#000000")} },
            "gray":  { "${'$'}value": ${color("#777777")} }
          }
        }
    """.trimIndent()

    private fun theme(name: String, text: String, surface: String) = name to """
        {
          "color": {
            "${'$'}type": "color",
            "text": { "primary": { "${'$'}value": "{palette.$text}", "${'$'}description": "Body text" } },
            "surface": { "default": { "${'$'}value": "{palette.$surface}" } }
          }
        }
    """.trimIndent()

    private fun contrast(min: Double) = "contrast.json" to """
        {
          "${'$'}extensions": {
            "io.github.patrikstar.plaza.contrast": [
              { "foreground": "color.text.primary", "background": "color.surface.default", "minRatio": $min }
            ]
          }
        }
    """.trimIndent()

    private fun generate(
        light: Pair<String, String> = theme("semantic.light.json", text = "black", surface = "white"),
        dark: Pair<String, String> = theme("semantic.dark.json", text = "white", surface = "black"),
        minRatio: Double = 4.5,
    ) = DesignTokensGenerator.generate(palette, mapOf("light" to light, "dark" to dark), contrast(minRatio))

    @Test
    fun `resolves aliases and emits Kotlin with both themes`() {
        val kotlin = generate().kotlinFiles.entries.single { it.key.endsWith("/PlazaColors.kt") }.value

        assertContains(kotlin, "public val textPrimary: Color,")
        assertContains(kotlin, "internal val LightPlazaColors: PlazaColors = PlazaColors(")
        assertContains(kotlin, "textPrimary = Color(0xFF000000)")
        assertContains(kotlin, "internal val DarkPlazaColors: PlazaColors = PlazaColors(")
        assertContains(kotlin, "textPrimary = Color(0xFFFFFFFF)")
        assertContains(kotlin, "Body text")
    }

    @Test
    fun `emits Swift accessors and a colorset with light and dark appearance`() {
        val swift = generate().swiftFiles

        assertContains(swift.getValue("PlazaColors.swift"), "static let plazaTextPrimary = Color(\"textPrimary\", bundle: .module)")
        val colorset = swift.getValue("Colors.xcassets/textPrimary.colorset/Contents.json")
        assertContains(colorset, "\"value\" : \"dark\"")
        assertContains(colorset, "\"red\" : \"0x00\"")
        assertContains(colorset, "\"red\" : \"0xFF\"")
    }

    @Test
    fun `fails when contrast is too low`() {
        val error = assertFailsWith<DesignTokenException> {
            generate(light = theme("semantic.light.json", text = "gray", surface = "white"))
        }
        assertContains(error.message!!, "[light] Contrast too low: color.text.primary on color.surface.default")
    }

    @Test
    fun `fails on unknown alias and reports the referencing token`() {
        val error = assertFailsWith<DesignTokenException> {
            generate(dark = theme("semantic.dark.json", text = "missing", surface = "black"))
        }
        assertContains(error.message!!, "Unknown token '{palette.missing}' referenced from 'color.text.primary'")
    }

    @Test
    fun `fails when a theme misses a token`() {
        val dark = "semantic.dark.json" to """
            { "color": { "${'$'}type": "color", "text": { "primary": { "${'$'}value": "{palette.white}" } } } }
        """.trimIndent()
        val error = assertFailsWith<DesignTokenException> { generate(dark = dark, minRatio = 1.0) }
        assertContains(error.message!!, "Theme 'dark' is missing token 'color.surface.default'")
    }

    @Test
    fun `detects alias cycles`() {
        val light = "semantic.light.json" to """
            {
              "color": {
                "${'$'}type": "color",
                "text": { "primary": { "${'$'}value": "{color.surface.default}" } },
                "surface": { "default": { "${'$'}value": "{color.text.primary}" } }
              }
            }
        """.trimIndent()
        val error = assertFailsWith<DesignTokenException> { generate(light = light) }
        assertContains(error.message!!, "Alias cycle")
    }

    @Test
    fun `WCAG contrast of black on white is 21 to 1`() {
        val ratio = SrgbColor(0.0, 0.0, 0.0).contrastWith(SrgbColor(1.0, 1.0, 1.0))
        assertEquals(21.0, ratio, absoluteTolerance = 1e-9)
    }

    @Test
    fun `hex fallback must agree with components`() {
        val bad = "palette.json" to """
            { "palette": { "${'$'}type": "color",
              "white": { "${'$'}value": { "colorSpace": "srgb", "components": [1, 1, 1], "hex": "#000000" } } } }
        """.trimIndent()
        val error = assertFailsWith<DesignTokenException> {
            DesignTokensGenerator.generate(
                bad,
                mapOf(
                    "light" to theme("semantic.light.json", "white", "white"),
                    "dark" to theme("semantic.dark.json", "white", "white"),
                ),
                contrast(1.0),
            )
        }
        assertTrue(error.message!!.contains("does not match components"))
    }
}
