package io.github.patrikstar.plaza.feature.home.presentation.home

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.home.presentation.navigation.OpenSettings

/**
 * The super-app's start screen (ADR-022). [miniApps] are all `MiniApp` bindings in Koin; they're fixed at build
 * time, so the state is ready at once: no loading, nothing to fail.
 */
public class HomeViewModel internal constructor(
    miniApps: List<MiniApp>,
    private val navigator: Navigator,
    private val openSettings: OpenSettings,
) : MviViewModel<HomeUiState, HomeIntent, HomeEffect>(HomeUiState()) {

    private val miniAppsById: Map<String, MiniApp> = miniApps.associateBy { it.id }

    init {
        require(miniAppsById.size == miniApps.size) { "Two mini-apps share an id: ${miniApps.map { it.id }}" }
        val tiles = miniApps.sortedBy { it.order }.map { MiniAppTile(it.id) }
        reduce { copy(tiles = tiles) }
    }

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.TileClicked -> miniAppsById[intent.id]?.let { navigator.navigate(it.entryRoute) }
            HomeIntent.SettingsClicked -> openSettings.open()
        }
    }
}
