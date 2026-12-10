package io.github.patrikstar.plaza.designtokens.parse

import io.github.patrikstar.plaza.designtokens.json.JsonValue
import io.github.patrikstar.plaza.designtokens.model.DimensionToken
import io.github.patrikstar.plaza.designtokens.model.DurationToken
import io.github.patrikstar.plaza.designtokens.model.EasingToken
import io.github.patrikstar.plaza.designtokens.model.FontFace
import io.github.patrikstar.plaza.designtokens.model.FoundationTokens
import io.github.patrikstar.plaza.designtokens.model.RawToken
import io.github.patrikstar.plaza.designtokens.model.TextStyleToken
import io.github.patrikstar.plaza.designtokens.resolve.ValueResolver

/**
 * Parses typography, dimension and motion tokens into typed models.
 *
 * Validation (all problems are collected in [errors]):
 * - dimensions must be in `px` (= dp on Android, pt on iOS); `rem` has no meaning in native apps;
 * - every font weight used by a text style must have a bundled font face;
 * - iOS text styles must be real Dynamic Type styles;
 * - cubic-bezier x values must be in 0..1 (CSS/DTCG rule).
 */
class FoundationParser(private val tokens: List<RawToken>) {

    val errors = mutableListOf<String>()
    private val resolver = ValueResolver(tokens)

    fun parse(): FoundationTokens {
        val faces = parseFontFaces()
        val result = FoundationTokens(
            fontFaces = faces.values.flatten().distinct().sortedBy { it.weight },
            typography = tokensOfType("typography").mapNotNull { parseTextStyle(it, faces) },
            dimensions = tokensOfType("dimension").mapNotNull { token ->
                dimensionPx(token.value, "${token.path}")?.let { DimensionToken(token.path, token.description, it) }
            },
            durations = tokensOfType("duration").mapNotNull(::parseDuration),
            easings = tokensOfType("cubicBezier").mapNotNull(::parseEasing),
        )
        errors += resolver.errors
        return result
    }

    // Keeps the order of the JSON files: spacing xxs..xxxl reads better than alphabetical.
    private fun tokensOfType(type: String) = tokens.filter { it.type == type }

    /** fontFamily name -> faces, from `$extensions."io.github.patrikstar.plaza.fontFaces"`. */
    private fun parseFontFaces(): Map<String, List<FontFace>> =
        tokensOfType("fontFamily").associate { token ->
            val family = (token.value as? JsonValue.Str)?.value ?: run {
                errors += "${token.path}: fontFamily must be a string"
                ""
            }
            val list = token.extensions?.members?.get(FONT_FACES) as? JsonValue.Arr
            if (list == null) errors += "${token.path}: missing \$extensions.\"$FONT_FACES\" (bundled font files)"
            family to list?.items.orEmpty().mapNotNull { item ->
                val obj = item as? JsonValue.Obj
                val weight = (obj?.members?.get("weight") as? JsonValue.Num)?.value?.toInt()
                val ps = (obj?.members?.get("postScriptName") as? JsonValue.Str)?.value
                val file = (obj?.members?.get("file") as? JsonValue.Str)?.value
                if (weight == null || ps == null || file == null) {
                    errors += "${token.path}: each font face needs weight, postScriptName and file"
                    null
                } else {
                    FontFace(weight, ps, file)
                }
            }
        }

    private fun parseTextStyle(token: RawToken, faces: Map<String, List<FontFace>>): TextStyleToken? {
        val where = token.path.toString()
        val value = resolver.resolveValue(token.value, where) as? JsonValue.Obj ?: run {
            errors += "$where: typography value must be an object"
            return null
        }
        fun field(name: String): JsonValue? = value.members[name]?.let { resolver.resolveValue(it, where) }

        val family = when (val f = field("fontFamily")) {
            is JsonValue.Str -> f.value
            is JsonValue.Arr -> (f.items.firstOrNull() as? JsonValue.Str)?.value
            else -> null
        } ?: run { errors += "$where: missing fontFamily"; return null }
        val size = field("fontSize")?.let { dimensionPx(it, "$where.fontSize") } ?: return null
        val weight = (field("fontWeight") as? JsonValue.Num)?.value?.toInt()
            ?: run { errors += "$where: fontWeight must be a number (e.g. 400)"; return null }
        val lineHeight = (field("lineHeight") as? JsonValue.Num)?.value
            ?: run { errors += "$where: lineHeight must be a number (multiplier of fontSize)"; return null }
        val letterSpacing = field("letterSpacing")?.let { dimensionPx(it, "$where.letterSpacing") } ?: 0.0

        val face = faces[family]?.firstOrNull { it.weight == weight } ?: run {
            errors += "$where: no bundled '$family' font face for weight $weight"
            return null
        }
        val ext = token.extensions?.members?.get(TYPOGRAPHY) as? JsonValue.Obj
        val iosStyle = (ext?.members?.get("iosTextStyle") as? JsonValue.Str)?.value
        if (iosStyle == null || iosStyle !in IOS_TEXT_STYLES) {
            errors += "$where: \$extensions.\"$TYPOGRAPHY\".iosTextStyle must be one of $IOS_TEXT_STYLES, got '$iosStyle'"
            return null
        }
        val tabular = (ext?.members?.get("tabularNumbers") as? JsonValue.Bool)?.value ?: false
        if (lineHeight <= 0.0) errors += "$where: lineHeight must be > 0"

        return TextStyleToken(token.path, token.description, family, face, size, lineHeight, letterSpacing, iosStyle, tabular)
    }

    private fun dimensionPx(raw: JsonValue, where: String): Double? {
        val value = resolver.resolveValue(raw, where) as? JsonValue.Obj
        val number = (value?.members?.get("value") as? JsonValue.Num)?.value
        val unit = (value?.members?.get("unit") as? JsonValue.Str)?.value
        return when {
            number == null -> { errors += "$where: dimension must be { \"value\": n, \"unit\": \"px\" }"; null }
            unit != "px" -> { errors += "$where: only 'px' is supported for native apps, got '$unit'"; null }
            else -> number
        }
    }

    private fun parseDuration(token: RawToken): DurationToken? {
        val where = token.path.toString()
        val value = resolver.resolveValue(token.value, where) as? JsonValue.Obj
        val number = (value?.members?.get("value") as? JsonValue.Num)?.value
        val millis = when ((value?.members?.get("unit") as? JsonValue.Str)?.value) {
            "ms" -> number
            "s" -> number?.times(1000)
            else -> null
        } ?: run { errors += "$where: duration must be { \"value\": n, \"unit\": \"ms\" | \"s\" }"; return null }
        return DurationToken(token.path, token.description, millis.toLong())
    }

    private fun parseEasing(token: RawToken): EasingToken? {
        val where = token.path.toString()
        val points = (resolver.resolveValue(token.value, where) as? JsonValue.Arr)?.items
            ?.map { (it as? JsonValue.Num)?.value }
        if (points == null || points.size != 4 || points.any { it == null }) {
            errors += "$where: cubicBezier must be [x1, y1, x2, y2]"
            return null
        }
        val (x1, y1, x2, y2) = points.map { it!! }
        if (x1 !in 0.0..1.0 || x2 !in 0.0..1.0) errors += "$where: cubicBezier x values must be within 0..1"
        return EasingToken(token.path, token.description, x1, y1, x2, y2)
    }

    companion object {
        const val FONT_FACES = "io.github.patrikstar.plaza.fontFaces"
        const val TYPOGRAPHY = "io.github.patrikstar.plaza.typography"

        /** SwiftUI `Font.TextStyle` cases. */
        val IOS_TEXT_STYLES = listOf(
            "largeTitle", "title", "title2", "title3", "headline", "subheadline",
            "body", "callout", "footnote", "caption", "caption2",
        )
    }
}
