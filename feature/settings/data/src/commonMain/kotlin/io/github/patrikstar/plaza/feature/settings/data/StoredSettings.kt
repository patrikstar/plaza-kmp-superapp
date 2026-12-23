package io.github.patrikstar.plaza.feature.settings.data

import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * The settings file's schema (ADR-025). Field numbers are the format: never reuse or renumber one, add new ones
 * with a default. Values are stable codes, not enum names or ordinals, so renaming an enum entry keeps old files
 * readable; an unknown code (from a newer app version) reads as the default.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class StoredSettings(
    @ProtoNumber(1) val theme: Int = THEME_SYSTEM,
    /** Empty: follow the device. */
    @ProtoNumber(2) val languageTag: String = "",
    /** Empty: the user never chose one, so it follows their country. */
    @ProtoNumber(3) val defaultCurrencyCode: String = "",
) {
    fun toAppSettings(country: Country?): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = when (theme) {
                THEME_LIGHT -> ThemeMode.Light
                THEME_DARK -> ThemeMode.Dark
                else -> ThemeMode.System
            },
            language = AppLanguage.entries.firstOrNull { it.tag == languageTag } ?: defaults.language,
            defaultCurrency = AppSettings.defaultCurrencyChoices.firstOrNull { it.code == defaultCurrencyCode }
                ?: country?.currency
                ?: defaults.defaultCurrency,
        )
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
    }
}

internal fun ThemeMode.toStored(): Int = when (this) {
    ThemeMode.System -> StoredSettings.THEME_SYSTEM
    ThemeMode.Light -> StoredSettings.THEME_LIGHT
    ThemeMode.Dark -> StoredSettings.THEME_DARK
}

internal fun AppLanguage.toStored(): String = tag.orEmpty()
