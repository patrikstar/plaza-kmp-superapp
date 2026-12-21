package io.github.patrikstar.plaza.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppTile
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.home.presentation.home.HomeIntent
import io.github.patrikstar.plaza.feature.home.presentation.home.HomeUiState
import io.github.patrikstar.plaza.feature.home.presentation.home.HomeViewModel
import io.github.patrikstar.plaza.feature.home.presentation.home.MiniAppTile
import io.github.patrikstar.plaza.feature.home.ui.resources.Res
import io.github.patrikstar.plaza.feature.home.ui.resources.home_settings
import io.github.patrikstar.plaza.feature.home.ui.resources.home_title
import io.github.patrikstar.plaza.feature.home.ui.resources.ic_settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun HomeRoute(
    appearances: List<MiniAppAppearance>,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HomeScreen(state = state, appearances = appearances, onIntent = viewModel::onIntent, modifier = modifier)
}

@Composable
internal fun HomeScreen(
    state: HomeUiState,
    appearances: List<MiniAppAppearance>,
    onIntent: (HomeIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearanceById = remember(appearances) { appearances.associateBy { it.id } }

    PlazaScreenScaffold(
        title = stringResource(Res.string.home_title),
        modifier = modifier,
        actions = {
            IconButton(onClick = { onIntent(HomeIntent.SettingsClicked) }) {
                Icon(
                    painter = painterResource(Res.drawable.ic_settings),
                    contentDescription = stringResource(Res.string.home_settings),
                )
            }
        },
    ) { contentPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = TileMinWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            items(state.tiles, key = { it.id }) { tile ->
                MiniAppTile(
                    appearance = appearanceById.requireAppearance(tile),
                    onClick = { onIntent(HomeIntent.TileClicked(tile.id)) },
                    badge = tile.badge,
                )
            }
        }
    }
}

/** Like a missing `entry<…>`: a mini-app the assembler gave no appearance is a wiring bug, so it fails loudly. */
private fun Map<String, MiniAppAppearance>.requireAppearance(tile: MiniAppTile): MiniAppAppearance =
    requireNotNull(get(tile.id)) { "No MiniAppAppearance for mini-app '${tile.id}': pass it to homeEntries()" }

private val TileMinWidth = 150.dp

@Preview
@Composable
private fun HomeEmptyPreview() {
    PlazaTheme(darkTheme = true) {
        // Tiles have their own previews (MiniAppTile); their appearances live in the mini-apps' modules.
        HomeScreen(state = HomeUiState(), appearances = emptyList(), onIntent = {})
    }
}
