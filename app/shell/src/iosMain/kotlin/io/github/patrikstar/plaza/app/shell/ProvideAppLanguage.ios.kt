package io.github.patrikstar.plaza.app.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

/**
 * `AppleLanguages` in the app's defaults is iOS's per-app language (what Settings › Plaza › Language writes), and
 * what Compose resources read through `NSLocale.preferredLanguages`. Removing it follows the device again.
 */
@Composable
internal actual fun ProvideAppLanguage(languageTag: String?, content: @Composable () -> Unit) {
    remember(languageTag) {
        val defaults = NSUserDefaults.standardUserDefaults
        if (languageTag == null) {
            defaults.removeObjectForKey(APPLE_LANGUAGES)
        } else {
            defaults.setObject(listOf(languageTag), forKey = APPLE_LANGUAGES)
        }
    }
    key(languageTag) { content() }
}

private const val APPLE_LANGUAGES = "AppleLanguages"
