package io.github.patrikstar.plaza.feature.home.presentation.home

public data class HomeUiState(
    val tiles: List<MiniAppTile> = emptyList(),
)

/** [id] is `MiniApp.id`: each UI looks up the tile's title and icon by it. */
public data class MiniAppTile(val id: String)

public sealed interface HomeIntent {
    public data class TileClicked(val id: String) : HomeIntent

    public data object SettingsClicked : HomeIntent
}

public sealed interface HomeEffect
