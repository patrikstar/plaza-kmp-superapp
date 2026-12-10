package io.github.patrikstar.plaza.designtokens.color

import io.github.patrikstar.plaza.designtokens.json.JsonValue
import kotlin.math.pow
import kotlin.math.roundToInt

/** A color in the sRGB color space, channels in 0.0..1.0. */
data class SrgbColor(val red: Double, val green: Double, val blue: Double, val alpha: Double = 1.0) {

    init {
        listOf(red, green, blue, alpha).forEach { require(it in 0.0..1.0) { "Channel out of range: $it" } }
    }

    val red8: Int get() = (red * 255).roundToInt()
    val green8: Int get() = (green * 255).roundToInt()
    val blue8: Int get() = (blue * 255).roundToInt()
    val alpha8: Int get() = (alpha * 255).roundToInt()

    /** `0xAARRGGBB`, the format Compose's `Color(Long)` expects. */
    val argbHex: String get() = "0x%02X%02X%02X%02X".format(alpha8, red8, green8, blue8)

    /** `#RRGGBB` for logs and docs. */
    val rgbHex: String get() = "#%02X%02X%02X".format(red8, green8, blue8)

    /** WCAG 2.x relative luminance. */
    val relativeLuminance: Double
        get() {
            fun linear(channel: Double): Double =
                if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
            return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
        }

    /** WCAG 2.x contrast ratio (1.0..21.0). Alpha is not composited: token pairs must be opaque. */
    fun contrastWith(other: SrgbColor): Double {
        val l1 = relativeLuminance
        val l2 = other.relativeLuminance
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    companion object {
        /**
         * Parses a DTCG 2025.10 color value:
         * `{ "colorSpace": "srgb", "components": [r, g, b], "alpha": 1, "hex": "#RRGGBB" }`.
         * Only sRGB is supported for now — other color spaces fail fast instead of being converted silently.
         */
        fun fromDtcg(value: JsonValue, where: String): SrgbColor {
            val obj = value as? JsonValue.Obj
                ?: throw IllegalArgumentException("$where: color must be an object (DTCG 2025.10), got $value")
            val colorSpace = (obj.members["colorSpace"] as? JsonValue.Str)?.value
            require(colorSpace == "srgb") { "$where: only colorSpace \"srgb\" is supported, got \"$colorSpace\"" }
            val components = (obj.members["components"] as? JsonValue.Arr)?.items
                ?.map { (it as? JsonValue.Num)?.value ?: throw IllegalArgumentException("$where: components must be numbers") }
                ?: throw IllegalArgumentException("$where: missing components")
            require(components.size == 3) { "$where: sRGB needs exactly 3 components" }
            val alpha = (obj.members["alpha"] as? JsonValue.Num)?.value ?: 1.0
            val color = SrgbColor(components[0], components[1], components[2], alpha)

            // Optional `hex` is a fallback for tools; if present it must agree with components.
            (obj.members["hex"] as? JsonValue.Str)?.value?.let { hex ->
                require(hex.equals(color.rgbHex, ignoreCase = true)) {
                    "$where: hex $hex does not match components (${color.rgbHex})"
                }
            }
            return color
        }
    }
}
