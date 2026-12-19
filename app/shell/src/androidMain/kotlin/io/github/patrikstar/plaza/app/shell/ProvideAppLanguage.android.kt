package io.github.patrikstar.plaza.app.shell

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * The Activity's configuration is left untouched and still holds the device locale, so "follow the device" needs no
 * saved copy. `Locale.setDefault` is what Compose resources and the number formatters read.
 */
@Composable
internal actual fun ProvideAppLanguage(languageTag: String?, content: @Composable () -> Unit) {
    val deviceConfiguration = LocalConfiguration.current
    val locale = languageTag?.let(Locale::forLanguageTag) ?: deviceConfiguration.locales[0]
    val configuration = remember(deviceConfiguration, locale) {
        Locale.setDefault(locale)
        Configuration(deviceConfiguration).apply { setLocale(locale) }
    }
    CompositionLocalProvider(LocalConfiguration provides configuration) {
        key(locale) { content() }
    }
}
