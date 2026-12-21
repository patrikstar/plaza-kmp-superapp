package io.github.patrikstar.plaza.feature.home.presentation.home

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.home.presentation.navigation.OpenSettings
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * The super-app's start screen (ADR-022). [miniApps] are all `MiniApp` bindings in Koin; they're fixed at build
 * time, so the state is ready at once: no loading, nothing to fail. [badges] come later, each on its own.
 */
public class HomeViewModel internal constructor(
    miniApps: List<MiniApp>,
    badges: List<MiniAppBadge>,
    private val navigator: Navigator,
    private val openSettings: OpenSettings,
) : MviViewModel<HomeUiState, HomeIntent, HomeEffect>(HomeUiState()) {

    private val miniAppsById: Map<String, MiniApp> = miniApps.associateBy { it.id }

    init {
        require(miniAppsById.size == miniApps.size) { "Two mini-apps share an id: ${miniApps.map { it.id }}" }
        val tiles = miniApps.sortedBy { it.order }.map { MiniAppTile(it.id) }
        reduce { copy(tiles = tiles) }
        badges.forEach(::observe)
    }

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.TileClicked -> miniAppsById[intent.id]?.let { navigator.navigate(it.entryRoute) }
            HomeIntent.SettingsClicked -> openSettings.open()
        }
    }

    private fun observe(badge: MiniAppBadge) {
        badge.count
            // Home works without a number; the mini-app itself shows what is wrong.
            .catch { emit(0) }
            .onEach { count ->
                reduce { copy(tiles = tiles.map { if (it.id == badge.id) it.copy(badge = count) else it }) }
            }
            .launchIn(viewModelScope)
    }
}
