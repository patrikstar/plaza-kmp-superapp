package io.github.patrikstar.plaza.designtokens.model

/** A font file bundled with the apps. */
data class FontFace(val weight: Int, val postScriptName: String, val file: String)

data class TextStyleToken(
    val path: TokenPath,
    val description: String?,
    val fontFamily: String,
    val face: FontFace,
    val fontSizePx: Double,
    /** DTCG: multiplier of fontSize. */
    val lineHeight: Double,
    val letterSpacingPx: Double,
    /** Dynamic Type style this text scales with on iOS, e.g. `body`. */
    val iosTextStyle: String,
    val tabularNumbers: Boolean,
) {
    val lineHeightPx: Double get() = fontSizePx * lineHeight
}

data class DimensionToken(val path: TokenPath, val description: String?, val px: Double)

data class DurationToken(val path: TokenPath, val description: String?, val millis: Long)

data class EasingToken(
    val path: TokenPath,
    val description: String?,
    val x1: Double,
    val y1: Double,
    val x2: Double,
    val y2: Double,
)

/** Theme-independent tokens: typography, dimensions, motion. */
data class FoundationTokens(
    val fontFaces: List<FontFace>,
    val typography: List<TextStyleToken>,
    val dimensions: List<DimensionToken>,
    val durations: List<DurationToken>,
    val easings: List<EasingToken>,
)
