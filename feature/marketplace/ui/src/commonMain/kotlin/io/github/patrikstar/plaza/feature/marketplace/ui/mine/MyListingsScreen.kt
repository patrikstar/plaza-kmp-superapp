package io.github.patrikstar.plaza.feature.marketplace.ui.mine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.mine.MyListingsViewModel
import io.github.patrikstar.plaza.feature.marketplace.ui.ListingRow
import io.github.patrikstar.plaza.feature.marketplace.ui.feed.previewListings
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_marketplace
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.my_listings_empty_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.my_listings_empty_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.my_listings_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.my_listings_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.sell
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun MyListingsRoute(modifier: Modifier = Modifier, viewModel: MyListingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    MyListingsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun MyListingsScreen(
    state: MyListingsUiState,
    onIntent: (MyListingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.my_listings_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(MyListingsIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(Res.string.sell),
                    onClick = { onIntent(MyListingsIntent.SellClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.my_listings_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.listings.isEmpty() -> StateMessage(
                title = stringResource(Res.string.my_listings_empty_title),
                body = stringResource(Res.string.my_listings_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_marketplace),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                items(state.listings, key = { it.id }) { item ->
                    ListingRow(item, onClick = { onIntent(MyListingsIntent.ListingClicked(item.id)) })
                }
            }
        }
    }
}

@Preview
@Composable
private fun MyListingsPreview() {
    PlazaTheme(darkTheme = true) {
        MyListingsScreen(MyListingsUiState(isLoading = false, listings = previewListings), onIntent = {})
    }
}
