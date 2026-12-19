package io.github.patrikstar.plaza.feature.settings.api

import kotlinx.coroutines.flow.Flow

/** Read-only settings for other features and the shell: they follow changes, only the Settings screen makes them. */
public interface AppSettingsSource {
    /** The stored settings, then every change. Emits [AppSettings] defaults when nothing is stored. */
    public val settings: Flow<AppSettings>
}
