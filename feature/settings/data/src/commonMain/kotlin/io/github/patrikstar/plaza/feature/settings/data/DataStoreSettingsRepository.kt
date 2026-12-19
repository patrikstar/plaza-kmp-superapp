package io.github.patrikstar.plaza.feature.settings.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.domain.SettingsRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Settings in one DataStore file. `updateData` is DataStore's own atomic read-modify-write, so concurrent writes of
 * different settings never lose one (ADR-024 needs no extra state here).
 */
internal class DataStoreSettingsRepository(private val dataStore: DataStore<StoredSettings>) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data.map { it.toAppSettings() }.distinctUntilChanged()

    override suspend fun setTheme(theme: ThemeMode): Outcome<Unit> = write { copy(theme = theme.toStored()) }

    override suspend fun setLanguage(language: AppLanguage): Outcome<Unit> =
        write { copy(languageTag = language.toStored()) }

    override suspend fun setDefaultCurrency(currency: Currency): Outcome<Unit> = write {
        require(currency in AppSettings.defaultCurrencyChoices) { "$currency is not offered as a default" }
        copy(defaultCurrencyCode = currency.code)
    }

    /** A [change] that throws writes nothing: the failure comes back as `Outcome.Failure`. */
    private suspend fun write(change: StoredSettings.() -> StoredSettings): Outcome<Unit> = outcomeOf {
        dataStore.updateData { it.change() }
    }.map { }
}
