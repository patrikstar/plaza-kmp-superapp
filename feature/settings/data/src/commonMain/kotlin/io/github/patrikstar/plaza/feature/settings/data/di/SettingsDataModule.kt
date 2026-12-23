package io.github.patrikstar.plaza.feature.settings.data.di

import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.auth.api.ResidenceSource
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.settings.data.DataStoreSettingsRepository
import io.github.patrikstar.plaza.feature.settings.data.StoredSettings
import io.github.patrikstar.plaza.feature.settings.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs a `DataStoreDirectory` from the assembler and the [ResidenceSource] from `feature:auth:data`. One repository, so one DataStore on the file (a second one would
 * fail); other features see it read-only as [AppSettingsSource].
 */
public val settingsDataModule: Module = module {
    single<SettingsRepository> { create(::settingsRepository) }
    single<AppSettingsSource> { create(::appSettingsSource) }
}

internal const val SETTINGS_FILE = "settings.pb"

private fun settingsRepository(
    directory: DataStoreDirectory,
    residence: ResidenceSource,
): SettingsRepository = DataStoreSettingsRepository(
    dataStore = directory.protoDataStore(
        fileName = SETTINGS_FILE,
        serializer = ProtoBufSerializer(StoredSettings.serializer(), defaultValue = StoredSettings()),
        // Lives as long as the app, like the repository: DataStore runs its writes in it.
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ),
    residence = residence,
)

private fun appSettingsSource(repository: SettingsRepository): AppSettingsSource = repository
