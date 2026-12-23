package io.github.patrikstar.plaza.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import io.github.patrikstar.plaza.core.designsystem.tokens.DarkPlazaColors
import io.github.patrikstar.plaza.core.designsystem.tokens.LightPlazaColors
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaColors
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaTextStyleToken
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaTypographyTokens
import io.github.patrikstar.plaza.core.designsystem.tokens.plazaFontFamily

/** Plaza text styles: generated token data + the bundled Geist font. */
@Immutable
public data class PlazaTypography(
    public val display: TextStyle,
    public val headline: TextStyle,
    public val title: TextStyle,
    /** The name in a list row: quieter than the amount next to it. */
    public val rowTitle: TextStyle,
    public val body: TextStyle,
    public val label: TextStyle,
    public val caption: TextStyle,
    /** Large balances; tabular digits. */
    public val amountHero: TextStyle,
    /** Amounts in lists; tabular digits. */
    public val amountRow: TextStyle,
)

private val LocalPlazaColors = staticCompositionLocalOf<PlazaColors> {
    error("PlazaColors not provided: wrap the UI in PlazaTheme { }")
}
private val LocalPlazaTypography = staticCompositionLocalOf<PlazaTypography> {
    error("PlazaTypography not provided: wrap the UI in PlazaTheme { }")
}

/**
 * Root theme for all Compose UI (Android and the iOS-Compose app).
 *
 * Provides two layers:
 * - `MaterialTheme`, mapped from our tokens, so stock Material 3 components look on-brand;
 * - `PlazaTheme.colors` / `.typography` for what Material has no slot for (amount colors, tabular figures).
 */
@Composable
public fun PlazaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkPlazaColors else LightPlazaColors
    val fontFamily = plazaFontFamily()
    val typography = remember(fontFamily) { plazaTypography(fontFamily) }

    CompositionLocalProvider(
        LocalPlazaColors provides colors,
        LocalPlazaTypography provides typography,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterialColorScheme(darkTheme),
            typography = typography.toMaterialTypography(),
            shapes = PlazaShapes,
            content = content,
        )
    }
}

/** Accessors for the current theme values, in the style of `MaterialTheme.colorScheme`. */
public object PlazaTheme {
    public val colors: PlazaColors
        @Composable @ReadOnlyComposable
        get() = LocalPlazaColors.current

    public val typography: PlazaTypography
        @Composable @ReadOnlyComposable
        get() = LocalPlazaTypography.current
}

private val PlazaShapes = Shapes(
    small = RoundedCornerShape(PlazaRadius.sm),
    medium = RoundedCornerShape(PlazaRadius.md),
    large = RoundedCornerShape(PlazaRadius.lg),
    extraLarge = RoundedCornerShape(PlazaRadius.xl),
)

private fun plazaTypography(family: FontFamily) = PlazaTypography(
    display = PlazaTypographyTokens.display.toTextStyle(family),
    headline = PlazaTypographyTokens.headline.toTextStyle(family),
    title = PlazaTypographyTokens.title.toTextStyle(family),
    rowTitle = PlazaTypographyTokens.rowTitle.toTextStyle(family),
    body = PlazaTypographyTokens.body.toTextStyle(family),
    label = PlazaTypographyTokens.label.toTextStyle(family),
    caption = PlazaTypographyTokens.caption.toTextStyle(family),
    amountHero = PlazaTypographyTokens.amountHero.toTextStyle(family),
    amountRow = PlazaTypographyTokens.amountRow.toTextStyle(family),
)

private fun PlazaTextStyleToken.toTextStyle(family: FontFamily) = TextStyle(
    fontFamily = family,
    fontWeight = fontWeight,
    fontSize = fontSize,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
    // OpenType "tnum": every digit has the same width, so amounts don't jitter or misalign.
    fontFeatureSettings = if (tabularNumbers) "tnum" else null,
)

private fun PlazaTypography.toMaterialTypography(): Typography = Typography().copy(
    displayLarge = display,
    displayMedium = display,
    displaySmall = headline,
    headlineLarge = headline,
    headlineMedium = headline,
    headlineSmall = title,
    titleLarge = title,
    titleMedium = label,
    titleSmall = label,
    bodyLarge = body,
    bodyMedium = body,
    bodySmall = caption,
    labelLarge = label,
    labelMedium = caption,
    labelSmall = caption,
)

private fun PlazaColors.toMaterialColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = brandPrimary,
        onPrimary = onBrand,
        primaryContainer = brandPrimary,
        onPrimaryContainer = onBrand,
        secondary = accentMint,
        onSecondary = bgCanvas,
        // Material's own defaults are lilac: every role a component can pick needs a Plaza color.
        secondaryContainer = tintIndigo,
        onSecondaryContainer = onTintIndigo,
        tertiary = onTintCoral,
        onTertiary = tintCoral,
        tertiaryContainer = tintCoral,
        onTertiaryContainer = onTintCoral,
        errorContainer = tintCoral,
        onErrorContainer = onTintCoral,
        background = bgCanvas,
        onBackground = textPrimary,
        surface = surfaceDefault,
        onSurface = textPrimary,
        surfaceVariant = surfaceRaised,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = bgCanvas,
        surfaceContainerLow = surfaceDefault,
        surfaceContainer = surfaceDefault,
        surfaceContainerHigh = surfaceRaised,
        surfaceContainerHighest = surfaceRaised,
        outline = borderSubtle,
        outlineVariant = borderSubtle,
        error = amountNegative,
        onError = onBrand,
    )
}
