package io.github.patrikstar.plaza.app.shell.splash

import androidx.compose.ui.graphics.Color

/**
 * The system splash screen can't read theme tokens and looks the same in light and dark, so the mark that continues
 * it repeats its fixed colors (`design/brand/README.md`) instead of `brandPrimary`, which differs in dark.
 */
internal object SplashColors {
    val Circle = Color(0xFF4B4BE0)
    val Dot = Color(0xFFFFFFFF)
    val Center = Color(0xFF2EE6A6)
}
