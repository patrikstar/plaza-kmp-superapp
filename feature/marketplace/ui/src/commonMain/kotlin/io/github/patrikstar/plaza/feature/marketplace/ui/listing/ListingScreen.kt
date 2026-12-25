package io.github.patrikstar.plaza.feature.marketplace.ui.listing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingDay
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.listing.ListingViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.categoryText
import io.github.patrikstar.plaza.feature.marketplace.ui.conditionText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.date_today
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.date_yesterday
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_edit
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_greeting
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_mine
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_photo
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_take_down_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_write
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

    ListingScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is ListingDialog.ConfirmTakeDown) {
                ConfirmDialog(
                    title = stringResource(Res.string.listing_take_down_title, dialog.title),
                    body = stringResource(Res.string.listing_take_down_body),
                    confirmText = stringResource(Res.string.listing_take_down_confirm),
                    onConfirm = { viewModel.onIntent(ListingIntent.TakeDownConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun ListingScreen(state: ListingUiState, onIntent: (ListingIntent) -> Unit, modifier: Modifier = Modifier) {
    PlazaScreenScaffold(
        title = stringResource(if (state.isMine) Res.string.listing_mine else Res.string.listing_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ListingIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                val greeting = stringResource(Res.string.listing_greeting, state.title)
                PlazaButton(
                    text = stringResource(if (state.isMine) Res.string.listing_edit else Res.string.listing_write),
                    onClick = {
                        onIntent(
                            if (state.isMine) ListingIntent.EditClicked else ListingIntent.WriteClicked(greeting),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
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
                if (state.isMine) {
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
                } else {
                    PlazaListRow(
                        title = state.sellerName,
                        subtitle = stringResource(Res.string.listing_seller),
                        leading = { InitialAvatar(state.sellerName) },
                    )
                }
            }
        }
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
        Text(state.price, style = PlazaTheme.typography.headline)
        Text(state.title, style = PlazaTheme.typography.title, modifier = Modifier.semantics { heading() })
        Caption("${categoryText(state.category)} · ${conditionText(state.condition)}")
        Caption(listOfNotNull(state.city, state.publishedOn?.let { dayText(it) }).joinToString(" · "))
    }
    PlazaCard(Modifier.fillMaxWidth()) {
        SelectionContainer { Text(state.description, style = PlazaTheme.typography.body) }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
}

@Composable
private fun dayText(day: ListingDay): String = when {
    day.isToday -> stringResource(Res.string.date_today)
    day.isYesterday -> stringResource(Res.string.date_yesterday)
    else -> PlazaStrings.longDate(day.day, day.month, day.year)
}

private const val PHOTO_RATIO = 4f / 3f

private val previewState = ListingUiState(
    isLoading = false,
    title = "City bike with a basket",
    price = "₴ 6 500,00",
    description = "Seven gears, new tyres. Ready to ride.",
    category = CategoryUi.Sport,
    condition = ConditionUi.Used,
    city = "Lviv",
    sellerName = "Olena",
    photoUrls = listOf("1", "2"),
    publishedOn = ListingDay(2026, 12, 18, isToday = false, isYesterday = false),
)

@Preview
@Composable
private fun ListingPreview() {
    PlazaTheme(darkTheme = false) { ListingScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun MyListingPreview() {
    PlazaTheme(darkTheme = true) { ListingScreen(previewState.copy(isMine = true), onIntent = {}) }
}
