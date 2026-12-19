package io.github.patrikstar.plaza.app.shell

import androidx.compose.runtime.Composable

/**
 * Shows [content] in the language [languageTag] (BCP 47), or the device's for `null` (ADR-025).
 *
 * Compose resources pick strings by the platform's current locale, which no CompositionLocal controls, so each
 * platform switches that locale and [content] is rebuilt under a new key: screens keep their place in the back stack
 * (the Navigator lives outside the composition), but the ViewModels of open screens start again.
 */
@Composable
internal expect fun ProvideAppLanguage(languageTag: String?, content: @Composable () -> Unit)
