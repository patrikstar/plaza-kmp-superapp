package io.github.patrikstar.plaza.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/** A soft fill that tells one thing from another: a mini-app, an account, a person. Never the only signal (ADR-010). */
public enum class PlazaTint {
    Coral,
    Mint,
    Amber,
    Indigo,
    Pink,
    Sky,
    ;

    public val container: Color
        @Composable @ReadOnlyComposable
        get() = when (this) {
            Coral -> PlazaTheme.colors.tintCoral
            Mint -> PlazaTheme.colors.tintMint
            Amber -> PlazaTheme.colors.tintAmber
            Indigo -> PlazaTheme.colors.tintIndigo
            Pink -> PlazaTheme.colors.tintPink
            Sky -> PlazaTheme.colors.tintSky
        }

    /** Icons and letters on [container]. */
    public val content: Color
        @Composable @ReadOnlyComposable
        get() = when (this) {
            Coral -> PlazaTheme.colors.onTintCoral
            Mint -> PlazaTheme.colors.onTintMint
            Amber -> PlazaTheme.colors.onTintAmber
            Indigo -> PlazaTheme.colors.onTintIndigo
            Pink -> PlazaTheme.colors.onTintPink
            Sky -> PlazaTheme.colors.onTintSky
        }

    public companion object {
        /** Fixed: with one more, almost every person and group would change its color. */
        private val ofNames = listOf(Coral, Mint, Amber, Indigo, Pink)

        /** The same name always gets the same tint, on every screen and device. */
        public fun of(name: String): PlazaTint = ofNames[name.hashCode().mod(ofNames.size)]
    }
}
