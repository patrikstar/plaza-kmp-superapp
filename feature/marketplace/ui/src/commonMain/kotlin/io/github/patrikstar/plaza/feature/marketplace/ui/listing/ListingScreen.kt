package io.github.patrikstar.plaza.feature.marketplace.ui.listing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingStatusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.MarketplaceDayUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.categoryText
import io.github.patrikstar.plaza.feature.marketplace.ui.conditionText
import io.github.patrikstar.plaza.feature.marketplace.ui.dayText
import io.github.patrikstar.plaza.feature.marketplace.ui.listingStatusText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_buy
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_edit
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_greeting
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_mine
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_order_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_photo
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_reserved_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_reserved_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_write
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_write_short
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ListingRoute(
    route: MarketplaceRoute.Listing,
    modifier: Modifier = Modifier,
    viewModel: ListingViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ListingScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is ListingDialog) Dialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun Dialog(dialog: ListingDialog, onIntent: (ListingIntent) -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        is ListingDialog.ConfirmTakeDown -> ConfirmDialog(
            title = stringResource(Res.string.listing_take_down_title, dialog.title),
            body = stringResource(Res.string.listing_take_down_body),
            confirmText = stringResource(Res.string.listing_take_down_confirm),
            onConfirm = { onIntent(ListingIntent.TakeDownConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        ListingDialog.Reserved -> MessageDialog(
            title = stringResource(Res.string.listing_reserved_title),
            body = stringResource(Res.string.listing_reserved_body),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun ListingScreen(
    state: ListingUiState,
    onIntent: (ListingIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(if (state.isMine) Res.string.listing_mine else Res.string.listing_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ListingIntent.BackClicked) },
        // My own sold listing without its order has nothing to offer.
        actionBar = if (state.isLoading || (state.isMine && !state.canEdit && state.orderId == null)) {
            null
        } else {
            { Actions(state, onIntent) }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.listing_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines, Modifier.height(260.dp))
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                Photos(state.photoUrls)
                Details(state)
                if (!state.isMine) {
                    PlazaListRow(
                        title = state.sellerName,
                        subtitle = stringResource(Res.string.listing_seller),
                        leading = { InitialAvatar(state.sellerName) },
                    )
                }
                if (state.canTakeDown) {
                    TextButton(
                        onClick = { onIntent(ListingIntent.TakeDownClicked) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(Res.string.listing_take_down),
                            style = PlazaTheme.typography.label,
                            color = PlazaTheme.colors.amountNegative,
                        )
                    }
                }
            }
        }
    }
}

/** What the user most likely wants next, and beside it writing to the seller. */
@Composable
private fun RowScope.Actions(state: ListingUiState, onIntent: (ListingIntent) -> Unit) {
    val main = when {
        state.orderId != null -> Res.string.listing_order_open to ListingIntent.OrderClicked
        state.canEdit -> Res.string.listing_edit to ListingIntent.EditClicked
        state.canBuy -> Res.string.listing_buy to ListingIntent.BuyClicked
        else -> null
    }
    if (!state.isMine) {
        val greeting = stringResource(Res.string.listing_greeting, state.title)
        PlazaButton(
            text = stringResource(if (main == null) Res.string.listing_write else Res.string.listing_write_short),
            onClick = { onIntent(ListingIntent.WriteClicked(greeting)) },
            modifier = Modifier.weight(1f),
            style = if (main == null) PlazaButtonStyle.Primary else PlazaButtonStyle.Secondary,
        )
    }
    main?.let { (text, intent) ->
        PlazaButton(stringResource(text), onClick = { onIntent(intent) }, modifier = Modifier.weight(1f))
    }
}

/** Photos of any shape are shown whole. */
@Composable
private fun Photos(urls: List<String>) {
    val pager = rememberPagerState { urls.size }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(PlazaRadius.lg))) {
        HorizontalPager(state = pager, key = { urls[it] }) { page ->
            PlazaPhoto(
                url = urls[page],
                contentDescription = stringResource(Res.string.listing_photo, page + 1, urls.size),
                modifier = Modifier.fillMaxWidth().aspectRatio(PHOTO_RATIO),
                contentScale = ContentScale.Fit,
            )
        }
        if (urls.size > 1) {
            Text(
                text = "${pager.currentPage + 1} / ${urls.size}",
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(PlazaSpacing.sm)
                    .background(PlazaTheme.colors.surfaceDefault, RoundedCornerShape(PlazaRadius.full))
                    .padding(horizontal = PlazaSpacing.sm, vertical = PlazaSpacing.xxs)
                    // The photo itself says which one it is.
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun Details(state: ListingUiState) {
    PlazaCard(Modifier.fillMaxWidth()) {
        listingStatusText(state.status)?.let {
            Text(it, style = PlazaTheme.typography.label, color = PlazaTheme.colors.statusWarning)
        }
        Text(state.price, style = PlazaTheme.typography.headline)
        Text(state.title, style = PlazaTheme.typography.title, modifier = Modifier.semantics { heading() })
        PlazaCaption("${categoryText(state.category)} · ${conditionText(state.condition)}")
        PlazaCaption(listOfNotNull(state.city, state.publishedOn?.let { dayText(it) }).joinToString(" · "))
    }
    PlazaCard(Modifier.fillMaxWidth()) {
        SelectionContainer { Text(state.descriptionText, style = PlazaTheme.typography.body) }
    }
}

private const val PHOTO_RATIO = 4f / 3f

private val previewState = ListingUiState(
    isLoading = false,
    title = "City bike with a basket",
    price = "₴ 6 500,00",
    descriptionText = "Seven gears, new tyres. Ready to ride.",
    category = CategoryUi.Sport,
    condition = ConditionUi.Used,
    city = "Lviv",
    sellerName = "Olena",
    photoUrls = listOf("1", "2"),
    publishedOn = MarketplaceDayUi(2026, 12, 18, isToday = false, isYesterday = false),
)

@Preview
@Composable
private fun ListingPreview() {
    PlazaTheme(darkTheme = false) { ListingScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun MyListingPreview() {
    PlazaTheme(darkTheme = true) {
        ListingScreen(
            previewState.copy(isMine = true, status = ListingStatusUi.Reserved, orderId = "order"),
            onIntent = {},
        )
    }
}
