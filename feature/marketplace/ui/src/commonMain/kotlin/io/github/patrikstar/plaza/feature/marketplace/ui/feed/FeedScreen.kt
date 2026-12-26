package io.github.patrikstar.plaza.feature.marketplace.ui.feed

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRoundButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSearchField
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingItem
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedItem
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedViewModel
import io.github.patrikstar.plaza.feature.marketplace.ui.TextChip
import io.github.patrikstar.plaza.feature.marketplace.ui.categoryText
import io.github.patrikstar.plaza.feature.marketplace.ui.conditionText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_all
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_empty_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_empty_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_error
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_not_found_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_not_found_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_saved
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_search_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.feed_search_placeholder
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_active
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_my_listings
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_orders
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_search
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.marketplace_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.my_listings_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.sell
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun FeedRoute(modifier: Modifier = Modifier, viewModel: FeedViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val listings = viewModel.listings.collectAsLazyPagingItems()

    FeedScreen(state = state, listings = listings, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun FeedScreen(
    state: FeedUiState,
    listings: LazyPagingItems<FeedItem>,
    onIntent: (FeedIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.marketplace_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(FeedIntent.BackClicked) },
        actions = {
            if (!state.isSearching) {
                PlazaRoundButton(
                    icon = painterResource(Res.drawable.ic_orders),
                    contentDescription = stringResource(Res.string.orders_title),
                    onClick = { onIntent(FeedIntent.OrdersClicked) },
                )
                PlazaRoundButton(
                    icon = painterResource(Res.drawable.ic_my_listings),
                    contentDescription = stringResource(Res.string.my_listings_title),
                    onClick = { onIntent(FeedIntent.MyListingsClicked) },
                )
                PlazaRoundButton(
                    icon = painterResource(Res.drawable.ic_search),
                    contentDescription = stringResource(Res.string.feed_search_open),
                    onClick = { onIntent(FeedIntent.SearchClicked) },
                )
            }
        },
        searchField = if (state.isSearching) ({ FeedSearchField(state, onIntent) }) else null,
        actionBar = if (state.isSearching) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(Res.string.sell),
                    onClick = { onIntent(FeedIntent.SellClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { contentPadding -> FeedContent(state, listings, onIntent, contentPadding) }
    state.filtersForm?.let { FiltersSheet(it, canClear = state.activeFilters > 0, onIntent) }
    // The system's back does what the arrow does: the search closes first.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.isSearching,
        onBackCompleted = { onIntent(FeedIntent.BackClicked) },
    )
}

/** Local text state, as in the forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun FeedSearchField(state: FeedUiState, onIntent: (FeedIntent) -> Unit) {
    var text by rememberSaveable { mutableStateOf(state.searchText) }
    PlazaSearchField(
        value = text,
        onValueChange = {
            text = it
            onIntent(FeedIntent.SearchTextChanged(it))
        },
        placeholder = stringResource(Res.string.feed_search_placeholder),
    )
}

/** The chips stay in place above the listings. Every new search starts from its first result. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedContent(
    state: FeedUiState,
    listings: LazyPagingItems<FeedItem>,
    onIntent: (FeedIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val start = contentPadding.calculateStartPadding(LayoutDirection.Ltr)
    val end = contentPadding.calculateEndPadding(LayoutDirection.Ltr)
    val gridState = rememberSaveable(state.searchNumber, saver = LazyGridState.Saver) { LazyGridState() }
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()).imePadding()) {
        QuickFilters(state, onIntent, PaddingValues(start = start, end = end, bottom = PlazaSpacing.xs))
        PullToRefreshBox(
            isRefreshing = listings.loadState.refresh is LoadState.Loading && listings.itemCount > 0,
            onRefresh = listings::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = TILE_WIDTH),
                modifier = Modifier.fillMaxSize(),
                state = gridState,
                contentPadding =
                    PaddingValues(start = start, end = end, bottom = contentPadding.calculateBottomPadding()),
                horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                listings(state, listings, onIntent)
            }
        }
    }
}

@Composable
private fun QuickFilters(state: FeedUiState, onIntent: (FeedIntent) -> Unit, contentPadding: PaddingValues) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        val filters = if (state.activeFilters == 0) {
            stringResource(Res.string.filters)
        } else {
            stringResource(Res.string.filters_active, state.activeFilters)
        }
        TextChip(filters, selected = state.activeFilters > 0) { onIntent(FeedIntent.FiltersClicked) }
        TextChip(stringResource(Res.string.category_all), selected = state.category == null) {
            onIntent(FeedIntent.CategorySelected(null))
        }
        CategoryUi.entries.forEach { category ->
            TextChip(categoryText(category), selected = category == state.category) {
                onIntent(FeedIntent.CategorySelected(category))
            }
        }
    }
}

/** The pages, then what the next page is doing: loading, failed (retry), or nothing more. */
private fun LazyGridScope.listings(
    state: FeedUiState,
    listings: LazyPagingItems<FeedItem>,
    onIntent: (FeedIntent) -> Unit,
) {
    when (listings.loadState.refresh) {
        is LoadState.Loading -> if (listings.itemCount == 0) {
            items(count = SKELETON_TILES, key = { "skeleton-$it" }) {
                SkeletonCard(SkeletonRowLines, Modifier.height(SKELETON_HEIGHT))
            }
            return
        }
        is LoadState.Error -> {
            wholeRow("refresh-error") { LoadError(onRetry = listings::retry) }
            return
        }
        // Paging reports the end of the list on `append` only, never on `refresh`.
        is LoadState.NotLoading -> if (listings.loadState.append.endOfPaginationReached && listings.itemCount == 0) {
            wholeRow("empty") { if (state.isNarrowed) NothingFound() else NothingForSale() }
            return
        }
    }
    if (state.isSaved) {
        wholeRow("saved") {
            Text(
                stringResource(Res.string.feed_saved),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.statusWarning,
            )
        }
    }
    items(count = listings.itemCount, key = listings.itemKey { it.key }) { index ->
        listings[index]?.let { ListingTile(it.listing, onIntent) }
    }
    when (listings.loadState.append) {
        is LoadState.Loading -> wholeRow("append-loading") {
            Box(Modifier.fillMaxWidth().padding(PlazaSpacing.md), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is LoadState.Error -> wholeRow("append-error") { LoadError(onRetry = listings::retry) }
        is LoadState.NotLoading -> Unit
    }
}

private fun LazyGridScope.wholeRow(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun ListingTile(item: ListingItem, onIntent: (FeedIntent) -> Unit) {
    val openLabel = stringResource(Res.string.listing_open)
    Surface(
        onClick = { onIntent(FeedIntent.ListingClicked(item.id)) },
        modifier = Modifier.fillMaxWidth().semantics { onClick(label = openLabel, action = null) },
        shape = RoundedCornerShape(PlazaRadius.lg),
        color = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        Column {
            PlazaPhoto(item.coverUrl, contentDescription = null, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Column(Modifier.padding(PlazaSpacing.sm)) {
                Text(item.price, style = PlazaTheme.typography.label)
                // Two lines even for a short title, so the tiles of a row end at the same height.
                Text(
                    text = item.title,
                    style = PlazaTheme.typography.body,
                    minLines = TITLE_LINES,
                    maxLines = TITLE_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.city} · ${conditionText(item.condition)}",
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LoadError(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(PlazaSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.feed_error), style = PlazaTheme.typography.body)
        TextButton(onClick = onRetry) { Text(PlazaStrings.retry()) }
    }
}

@Composable
private fun NothingForSale() {
    SectionMessage(stringResource(Res.string.feed_empty_title), stringResource(Res.string.feed_empty_body))
}

@Composable
private fun NothingFound() {
    SectionMessage(stringResource(Res.string.feed_not_found_title), stringResource(Res.string.feed_not_found_body))
}

/** Two tiles side by side on the narrowest phones. */
private val TILE_WIDTH = 148.dp
private val SKELETON_HEIGHT = 220.dp
private const val SKELETON_TILES = 6
private const val TITLE_LINES = 2

internal val previewListings = listOf(
    ListingItem("1", "City bike with a basket", "₴ 6 500,00", ConditionUi.Used, "Lviv", coverUrl = ""),
    ListingItem("2", "Desk lamp", "₴ 450,00", ConditionUi.New, "Kyiv", coverUrl = ""),
    ListingItem(
        "3",
        "Winter jacket, size M, worn twice",
        "€ 60,00",
        ConditionUi.Used,
        "Ivano-Frankivsk",
        coverUrl = "",
    ),
)

@Preview
@Composable
private fun FeedPreview() {
    val loaded = LoadState.NotLoading(endOfPaginationReached = true)
    val page = PagingData.from(
        data = previewListings.map { FeedItem(it.id, it) },
        sourceLoadStates = LoadStates(refresh = loaded, prepend = loaded, append = loaded),
    )
    PlazaTheme(darkTheme = false) {
        FeedScreen(
            state = FeedUiState(activeFilters = 2, isSaved = true),
            listings = remember { flowOf(page) }.collectAsLazyPagingItems(),
            onIntent = {},
        )
    }
}
