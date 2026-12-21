package io.github.patrikstar.plaza.feature.home.presentation.home

public data class HomeUiState(
    val tiles: List<MiniAppTile> = emptyList(),
)

/**
 * [id] is `MiniApp.id`: each UI looks up the tile's title and icon by it. [badge]: the mini-app's `MiniAppBadge`, `0`
 * for none.
 */
public data class MiniAppTile(val id: String, val badge: Int = 0)

public sealed interface HomeIntent {
    public data class TileClicked(val id: String) : HomeIntent

    public data object SettingsClicked : HomeIntent
}

public sealed interface HomeEffect
